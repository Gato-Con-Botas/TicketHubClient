package com.cyberleek.frontend.service;

import com.cyberleek.frontend.model.Event;
import com.cyberleek.frontend.model.Reservation;
import com.cyberleek.frontend.model.ReservationItem;
import com.cyberleek.frontend.model.User;
import com.cyberleek.frontend.util.Formatters;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StripeWebCheckoutServer implements AutoCloseable {

    @FunctionalInterface
    public interface PaymentHandler {
        PayResponse pay(String paymentMethodToken) throws Exception;
    }

    @FunctionalInterface
    public interface CancelHandler {
        void cancel() throws Exception;
    }

    public static class PayResponse {
        public final boolean ok;
        public final int httpStatus;
        public final String code;
        public final String message;
        public final Integer attemptsRemaining;
        public final boolean terminal;
        public final long purchaseId;
        public final String ticketIssuance;
        public final int ticketCount;

        private PayResponse(boolean ok, int httpStatus, String code, String message,
                            Integer attemptsRemaining, boolean terminal,
                            long purchaseId, String ticketIssuance, int ticketCount) {
            this.ok = ok;
            this.httpStatus = httpStatus;
            this.code = code;
            this.message = message;
            this.attemptsRemaining = attemptsRemaining;
            this.terminal = terminal;
            this.purchaseId = purchaseId;
            this.ticketIssuance = ticketIssuance;
            this.ticketCount = ticketCount;
        }

        public static PayResponse success(long purchaseId, String ticketIssuance, int ticketCount, String message) {
            return new PayResponse(true, 200, "OK", message, null, true, purchaseId, ticketIssuance, ticketCount);
        }

        public static PayResponse failure(int httpStatus, String code, String message,
                                          Integer attemptsRemaining, boolean terminal) {
            return new PayResponse(false, httpStatus, code, message, attemptsRemaining, terminal, 0, null, 0);
        }
    }

    private final HttpServer server;
    private final ExecutorService executor;
    private final String nonce;
    private final String publishableKey;
    private final Reservation reservation;
    private final Event event;
    private final User buyer;
    private final PaymentHandler paymentHandler;
    private final CancelHandler cancelHandler;
    private final ObjectMapper mapper = new ObjectMapper();

    public StripeWebCheckoutServer(String publishableKey,
                                   Reservation reservation,
                                   Event event,
                                   User buyer,
                                   PaymentHandler paymentHandler,
                                   CancelHandler cancelHandler) throws IOException {
        this.publishableKey = publishableKey;
        this.reservation = reservation;
        this.event = event;
        this.buyer = buyer;
        this.paymentHandler = paymentHandler;
        this.cancelHandler = cancelHandler;
        this.nonce = UUID.randomUUID().toString();

        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        this.executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "stripe-web-checkout");
            t.setDaemon(true);
            return t;
        });
        this.server.setExecutor(this.executor);
        this.server.createContext("/checkout", this::handleCheckoutPage);
        this.server.createContext("/pay", this::handlePay);
        this.server.createContext("/cancel", this::handleCancel);
        this.server.start();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public String getNonce() {
        return nonce;
    }

    public String getCheckoutUrl() {
        return "http://127.0.0.1:" + getPort() + "/checkout?nonce=" + nonce;
    }

    private void handleCheckoutPage(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "text/plain; charset=utf-8", "Method Not Allowed");
            return;
        }
        if (!hasValidNonce(exchange)) {
            sendText(exchange, 403, "text/plain; charset=utf-8", "Sesión de pago inválida o expirada.");
            return;
        }
        String html = buildCheckoutHtml();
        sendText(exchange, 200, "text/html; charset=utf-8", html);
    }

    private void handlePay(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, Map.of("ok", false, "code", "METHOD_NOT_ALLOWED", "message", "Método no permitido"));
            return;
        }
        if (!hasValidNonce(exchange)) {
            sendJson(exchange, 403, Map.of("ok", false, "code", "INVALID_NONCE", "message", "Sesión de pago inválida"));
            return;
        }
        String raw = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String token;
        try {
            JsonNode body = mapper.readTree(raw);
            token = body.path("paymentMethodToken").asText("").trim();
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of("ok", false, "code", "VALIDATION_ERROR", "message", "Cuerpo JSON inválido"));
            return;
        }
        if (token.isBlank()) {
            sendJson(exchange, 400, Map.of("ok", false, "code", "VALIDATION_ERROR", "message", "Token de pago requerido"));
            return;
        }

        try {
            PayResponse result = paymentHandler.pay(token);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("ok", result.ok);
            payload.put("code", result.code);
            payload.put("message", result.message);
            payload.put("terminal", result.terminal);
            if (result.attemptsRemaining != null) {
                payload.put("attemptsRemaining", result.attemptsRemaining);
            }
            if (result.ok) {
                payload.put("purchaseId", result.purchaseId);
                payload.put("ticketIssuance", result.ticketIssuance);
                payload.put("ticketCount", result.ticketCount);
            }
            sendJson(exchange, result.httpStatus, payload);
        } catch (Exception e) {
            sendJson(exchange, 500, Map.of(
                    "ok", false,
                    "code", "INTERNAL_ERROR",
                    "message", e.getMessage() != null ? e.getMessage() : "Error procesando pago",
                    "terminal", false
            ));
        }
    }

    private void handleCancel(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, Map.of("ok", false, "message", "Método no permitido"));
            return;
        }
        if (!hasValidNonce(exchange)) {
            sendJson(exchange, 403, Map.of("ok", false, "message", "Sesión de pago inválida"));
            return;
        }
        try {
            cancelHandler.cancel();
            sendJson(exchange, 200, Map.of("ok", true, "message", "Reserva cancelada correctamente."));
        } catch (Exception e) {
            sendJson(exchange, 400, Map.of(
                    "ok", false,
                    "message", e.getMessage() != null ? e.getMessage() : "No se pudo cancelar la reserva."
            ));
        }
    }

    private boolean hasValidNonce(HttpExchange exchange) {
        String query = exchange.getRequestURI().getRawQuery();
        if (query == null) return false;
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                if ("nonce".equals(k) && nonce.equals(v)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void sendJson(HttpExchange exchange, int status, Object obj) throws IOException {
        sendText(exchange, status, "application/json; charset=utf-8", mapper.writeValueAsString(obj));
    }

    private void sendText(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String buildCheckoutHtml() {
        String eventTitle = event != null ? event.getTitle() : "Evento #" + reservation.getEventId();
        String eventDate = event != null ? Formatters.formatInstant(event.getStartsAt()) : "";
        String venueLine = (event != null && event.getVenue() != null)
                ? event.getVenue().getName() + " · " + event.getVenue().getCity()
                : "";
        String buyerName = buyer != null && buyer.getName() != null ? buyer.getName() : "";
        String buyerEmail = buyer != null && buyer.getEmail() != null ? buyer.getEmail() : "";
        String totalFmt = Formatters.formatMoney(reservation.getTotal());

        StringBuilder itemsHtml = new StringBuilder();
        for (ReservationItem item : reservation.getItems()) {
            BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            itemsHtml.append("<div class=\"item-row\"><span>")
                    .append(escapeHtml(item.getDisplayLabel()))
                    .append("</span><strong>")
                    .append(escapeHtml(Formatters.formatMoney(lineTotal)))
                    .append("</strong></div>");
        }

        String template = """
                <!DOCTYPE html>
                <html lang="es">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>TicketHub · Pago Seguro con Stripe</title>
                  <script src="https://js.stripe.com/v3/"></script>
                  <style>
                    * { box-sizing: border-box; font-family: 'Segoe UI', system-ui, -apple-system, sans-serif; }
                    body { margin: 0; min-height: 100vh; background: #0b0c16; color: #f1f5f9; display: flex; flex-direction: column; }
                    .topbar { background: #131426; border-bottom: 1px solid #2a2b4a; padding: 16px 28px; display: flex; justify-content: space-between; align-items: center; }
                    .brand { font-size: 22px; font-weight: 700; color: #17a2b8; }
                    .timer { font-size: 18px; font-weight: 700; color: #ffb300; background: #1a1b2f; padding: 8px 14px; border-radius: 8px; border: 1px solid #2a2b4a; }
                    .main { flex: 1; display: flex; justify-content: center; align-items: flex-start; gap: 24px; padding: 36px 20px; flex-wrap: wrap; }
                    .card { background: #1a1b2f; border: 1px solid #2a2b4a; border-radius: 12px; padding: 24px; width: 440px; max-width: 100%; box-shadow: 0 10px 30px rgba(0,0,0,0.4); }
                    h2 { margin: 0 0 8px 0; font-size: 20px; }
                    .muted { color: #94a3b8; font-size: 13px; margin: 0 0 14px 0; }
                    .items { border-top: 1px solid #2a2b4a; border-bottom: 1px solid #2a2b4a; padding: 12px 0; margin: 14px 0; display: flex; flex-direction: column; gap: 8px; }
                    .item-row { display: flex; justify-content: space-between; font-size: 14px; }
                    .total-row { display: flex; justify-content: space-between; align-items: center; font-size: 18px; font-weight: 700; margin-top: 8px; }
                    .price { color: #4dd0e1; font-size: 22px; }
                    label { display: block; font-size: 13px; color: #cbd5e1; margin: 12px 0 6px; }
                    input[type="text"], input[type="email"] { width: 100%; padding: 11px 12px; background: #0b0c16; border: 1px solid #3a3b5a; border-radius: 6px; color: #fff; font-size: 14px; }
                    #card-element { padding: 12px; background: #0b0c16; border: 1px solid #3a3b5a; border-radius: 6px; }
                    .btn { width: 100%; margin-top: 18px; padding: 13px; border: none; border-radius: 6px; font-size: 15px; font-weight: 700; cursor: pointer; }
                    .btn-primary { background: #17a2b8; color: #fff; }
                    .btn-primary:hover:not(:disabled) { background: #13889a; }
                    .btn-primary:disabled { opacity: 0.6; cursor: not-allowed; }
                    .btn-danger { background: transparent; border: 1px solid #c62828; color: #ff6b6b; margin-top: 10px; }
                    .btn-danger:hover:not(:disabled) { background: rgba(198, 40, 40, 0.15); }
                    .msg { margin-top: 14px; padding: 12px; border-radius: 8px; font-size: 14px; display: none; }
                    .msg.error { display: block; background: #5c1919; border: 1px solid #c62828; color: #fecaca; }
                    .msg.success { display: block; background: #144d26; border: 1px solid #2e7d32; color: #dcfce7; }
                    .msg.info { display: block; background: #1e293b; border: 1px solid #334155; color: #e2e8f0; }
                    .stripe-badge { margin-top: 14px; text-align: center; font-size: 12px; color: #8a8b9f; }
                  </style>
                </head>
                <body>
                  <div class="topbar">
                    <div>
                      <div class="brand">TicketHub</div>
                      <div style="font-size:12px;color:#94a3b8;">Checkout Seguro · Stripe</div>
                    </div>
                    <div class="timer">Tiempo restante: <span id="countdown">--:--</span></div>
                  </div>
                  <div class="main">
                    <div class="card">
                      <h2>Resumen de Reserva</h2>
                      <p style="font-weight:600;margin:6px 0 4px;">{{EVENT_TITLE}}</p>
                      <p class="muted">{{EVENT_META}}</p>
                      <p class="muted">Reserva #{{RESERVATION_ID}}</p>
                      <div class="items">{{ITEMS_HTML}}</div>
                      <div class="total-row">
                        <span>Total a pagar</span>
                        <span class="price">{{TOTAL_FMT}}</span>
                      </div>
                    </div>

                    <div class="card">
                      <h2>Datos de Pago (Stripe)</h2>
                      <p class="muted">Ingresa los datos de tu tarjeta directamente en el formulario seguro de Stripe.</p>
                      <form id="payment-form">
                        <label for="billing-name">Nombre en la tarjeta</label>
                        <input id="billing-name" type="text" required value="{{BUYER_NAME}}" placeholder="Nombre completo" />

                        <label for="billing-email">Correo electrónico</label>
                        <input id="billing-email" type="email" required value="{{BUYER_EMAIL}}" placeholder="correo@ejemplo.com" />

                        <label>Tarjeta de crédito o débito</label>
                        <div id="card-element"></div>

                        <div id="status-msg" class="msg"></div>

                        <button id="pay-btn" type="submit" class="btn btn-primary">Pagar {{TOTAL_FMT}}</button>
                      </form>
                      <button id="cancel-btn" type="button" class="btn btn-danger">Cancelar Reserva</button>
                      <div class="stripe-badge">Procesado con Stripe Elements (Modo Prueba)</div>
                    </div>
                  </div>

                  <script>
                    const NONCE = {{NONCE_JSON}};
                    const PK = {{PK_JSON}};
                    let secondsLeft = {{SECONDS_LEFT}};

                    const countdownEl = document.getElementById('countdown');
                    const form = document.getElementById('payment-form');
                    const payBtn = document.getElementById('pay-btn');
                    const cancelBtn = document.getElementById('cancel-btn');
                    const msgEl = document.getElementById('status-msg');

                    function renderTimer() {
                      const m = String(Math.floor(secondsLeft / 60)).padStart(2, '0');
                      const s = String(secondsLeft % 60).padStart(2, '0');
                      countdownEl.textContent = m + ':' + s;
                    }
                    renderTimer();
                    const timerId = setInterval(() => {
                      if (secondsLeft > 0) secondsLeft--;
                      renderTimer();
                      if (secondsLeft <= 0) {
                        clearInterval(timerId);
                        showMsg('error', 'Tiempo agotado. La reserva expiró; regresa a la aplicación.');
                        payBtn.disabled = true;
                        cancelBtn.disabled = true;
                      }
                    }, 1000);

                    function showMsg(kind, text) {
                      msgEl.className = 'msg ' + kind;
                      msgEl.textContent = text;
                    }

                    if (typeof Stripe === 'undefined') {
                      showMsg('error', 'No se pudo cargar Stripe.js. Verifica tu conexión a internet.');
                      payBtn.disabled = true;
                    } else {
                      const stripe = Stripe(PK);
                      const elements = stripe.elements();
                      const card = elements.create('card', {
                        hidePostalCode: true,
                        style: {
                          base: {
                            color: '#ffffff',
                            fontSize: '15px',
                            '::placeholder': { color: '#64748b' }
                          },
                          invalid: { color: '#ff6b6b' }
                        }
                      });
                      card.mount('#card-element');

                      form.addEventListener('submit', async (e) => {
                        e.preventDefault();
                        payBtn.disabled = true;
                        cancelBtn.disabled = true;
                        showMsg('info', 'Validando tarjeta con Stripe...');

                        const name = document.getElementById('billing-name').value.trim();
                        const email = document.getElementById('billing-email').value.trim();
                        const pmRes = await stripe.createPaymentMethod({
                          type: 'card',
                          card: card,
                          billing_details: { name, email }
                        });

                        if (pmRes.error) {
                          showMsg('error', pmRes.error.message || 'Datos de tarjeta inválidos.');
                          payBtn.disabled = false;
                          cancelBtn.disabled = false;
                          return;
                        }

                        try {
                          const resp = await fetch('/pay?nonce=' + encodeURIComponent(NONCE), {
                            method: 'POST',
                            headers: { 'Content-Type': 'application/json' },
                            body: JSON.stringify({ paymentMethodToken: pmRes.paymentMethod.id })
                          });
                          const data = await resp.json();
                          if (data.ok) {
                            clearInterval(timerId);
                            showMsg('success', '¡Pago aprobado (Compra #' + data.purchaseId + ')! Regresa a la aplicación de escritorio TicketHub para ver tus boletos.');
                            payBtn.disabled = true;
                            cancelBtn.disabled = true;
                          } else {
                            let extra = data.attemptsRemaining !== undefined ? (' Intentos restantes: ' + data.attemptsRemaining) : '';
                            showMsg('error', (data.message || 'Error al procesar pago.') + extra);
                            if (data.terminal) {
                              clearInterval(timerId);
                              payBtn.disabled = true;
                              cancelBtn.disabled = true;
                            } else {
                              payBtn.disabled = false;
                              cancelBtn.disabled = false;
                            }
                          }
                        } catch (err) {
                          showMsg('error', 'Error comunicando con la aplicación TicketHub.');
                          payBtn.disabled = false;
                          cancelBtn.disabled = false;
                        }
                      });
                    }

                    cancelBtn.addEventListener('click', async () => {
                      cancelBtn.disabled = true;
                      payBtn.disabled = true;
                      try {
                        const resp = await fetch('/cancel?nonce=' + encodeURIComponent(NONCE), { method: 'POST' });
                        const data = await resp.json();
                        clearInterval(timerId);
                        showMsg(data.ok ? 'success' : 'error', data.message || 'Reserva cancelada. Puedes volver a la aplicación.');
                      } catch (err) {
                        showMsg('error', 'No se pudo cancelar desde el navegador; inténtalo en la app.');
                        cancelBtn.disabled = false;
                        payBtn.disabled = false;
                      }
                    });
                  </script>
                </body>
                </html>
                """;

        try {
            String eventMeta = escapeHtml(eventDate) + (venueLine.isEmpty() ? "" : " · " + escapeHtml(venueLine));
            return template
                    .replace("{{EVENT_TITLE}}", escapeHtml(eventTitle))
                    .replace("{{EVENT_META}}", eventMeta)
                    .replace("{{RESERVATION_ID}}", String.valueOf(reservation.getId()))
                    .replace("{{ITEMS_HTML}}", itemsHtml.toString())
                    .replace("{{TOTAL_FMT}}", escapeHtml(totalFmt))
                    .replace("{{BUYER_NAME}}", escapeHtml(buyerName))
                    .replace("{{BUYER_EMAIL}}", escapeHtml(buyerEmail))
                    .replace("{{NONCE_JSON}}", mapper.writeValueAsString(nonce))
                    .replace("{{PK_JSON}}", mapper.writeValueAsString(publishableKey))
                    .replace("{{SECONDS_LEFT}}", String.valueOf(Math.max(0, reservation.getSecondsRemaining())));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo construir la página de checkout", e);
        }
    }

    private static String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
