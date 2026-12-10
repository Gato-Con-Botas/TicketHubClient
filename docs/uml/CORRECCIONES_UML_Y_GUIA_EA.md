# Guía de Ejecución en Enterprise Architect y Correcciones UML 2.5 — TicketHub

## 1. Cómo ejecutar el script JS en Enterprise Architect 15.2 y exportar los PNG

1. Abre **Enterprise Architect** (`15.2` o superior) y abre un proyecto existente o crea uno nuevo (`File > New Project`, formato `.qea` o `.eapx`).
2. Abre la ventana de Scripting: menú **Specialize > Tools > Scripting** (o `Alt + F10`).
3. Haz clic derecho sobre un grupo (por ejemplo *Normal* o crea un grupo nuevo *TicketHub*) -> **New Script > JScript**.
4. Abre el archivo [TicketHub_EA_Generar_Diagramas.js](TicketHub_EA_Generar_Diagramas.js), copia todo su contenido y pégalo en el editor de EA.
5. Presiona **Run** (`Play` ▶). El script:
   - Crea (de forma idempotente) el paquete raíz `TicketHub_UML_Azure` con **7 subpaquetes** y **19 diagramas independientes**.
   - Exporta automáticamente cada diagrama como imagen `.png` dentro de:
     `C:\Users\Hi-ya\IdeaProjects\TicketHubClient\docs\uml\exports\`

### Lista de los 19 diagramas generados por separado
1. `01_Diagrama_Contexto_TicketHub.png` — Contexto SOA desplegado en Azure (`172.178.124.159`).
2. `02_CU_IdentityService.png` — Casos de Uso (`CU-01`, `CU-02`, `CU-14`, `CU-15a`, `CU-15b`).
3. `03_CU_CatalogService.png` — Casos de Uso (`CU-03`, `CU-04`, `CU-12`, `CU-16`).
4. `04_CU_InventoryService.png` — Casos de Uso (`CU-05`, `CU-06`, `CU-07`).
5. `05_CU_PurchaseAndTicketService.png` — Casos de Uso (`CU-08`, `CU-09`, `CU-10`, `CU-11`, `CU-13`).
6. `06_Diagrama_Clases_Dominio.png` — Vista Lógica UML 2.5 con tipos de dominio, enumeraciones y composiciones.
7. `07_Diagrama_Componentes.png` — Vista de Implementación con interfaces provistas/requeridas (*lollipop/socket*) y los 5 servicios operativos.
8. `08_Seq_CU02_IniciarSesion.png` — Secuencia UML 2.5 (fragmento `alt`, retornos discontinuos).
9. `09_Seq_CU06_ReservarAsiento.png` — Secuencia UML 2.5 con concurrencia MySQL (`SELECT ... FOR UPDATE`).
10. `10_Seq_CU08_ProcesarCompra.png` — Secuencia actualizada con **Stripe Checkout Session** desde el servidor + emisión QR en `TicketService`.
11. `11_Seq_CU11_ValidarBoleto.png` — Secuencia de validación JWS (`TicketService` operativo).
12. `12_Seq_CU15_RegistrarOrganizador.png` — Secuencia de alta enriquecida de organizador + Mailpit SMTP.
13. `13_Diagrama_Despliegue_Azure.png` — Topología en **VM Linux Azure (`172.178.124.159`)** + GitHub Actions CI/CD + Clientes JavaFX/Android + Stripe Cloud.
14. `14_ER_Identity.png` — Tablas `identity_users` e `identity_refresh_tokens`.
15. `15_ER_Catalog.png` — Tablas `catalog_venues`, `catalog_events` y `catalog_event_staff`.
16. `16_ER_Inventory.png` — Tablas `inventory_zones`, `inventory_reservations`, `inventory_seats` e `inventory_reservation_items`.
17. `17_ER_Purchase.png` — Tablas `purchase_purchases`, `purchase_purchase_items` y `purchase_payment_attempts`.
18. `18_ER_Ticket.png` — Tabla `ticket_tickets`.
19. `19_ER_Completo_TicketHub.png` — Vista panorámica de los 5 esquemas aislados y sus referencias lógicas.

---

## 2. Correcciones de Notación UML 2.5 aplicadas (referencia: *musa.* en `ProyectoFinal_USI.pdf` págs. 5, 22–49 y `uml-diagrams.org`)

1. **Diagrama de Contexto (`01_Diagrama_Contexto_TicketHub`):**
   - Actores y sistemas externos modelados como rectángulos planos sin compartimentos de clase ni estereotipos invasivos (siguiendo pág. 5 de *musa.*), diferenciando los sistemas externos (`Stripe Checkout API`, `Mailpit SMTP`, `MinIO Object Storage`) con etiqueta `(Sistema externo)`.
   - Flujos bidireccionales separados en carriles ortogonales independientes (`Mode=3;TREE=OS;`) para eliminar empalmes entre etiquetas de ida y retorno.

2. **Diagramas de Casos de Uso (`02`–`05`):**
   - **Asociaciones Actor ↔ Caso de Uso:** Líneas sólidas sin punta de flecha (*Association* con dirección `Unspecified`), siguiendo la notación estándar UML 2.5 observada en `ProyectoFinal_USI.pdf` (pág. 22) y `uml-diagrams.org`.
   - **Estereotipos inválidos eliminados:** Se eliminaron `<<alta de Staff>>` y `<<alta de Organizer>>`; en su lugar se separaron explícitamente `CU-15a Registrar organizador` y `CU-15b Registrar personal (STAFF)`.
   - **Dirección correcta de `«extend»` e `«include»`:** La flecha discontinua `«extend»` apunta **del caso extensor hacia el caso base** (`CU-04 -> CU-03` y `CU-07 -> CU-06`), mientras `«include»` apunta **del caso base hacia el incluido** (`CU-06 -> CU-05` y `CU-08 -> CU-09`).
   - **Óvalos y límites ampliados:** Tamaño ajustado (`250×74` px) para evitar cortes de texto en `CU-12`, `CU-08`, `CU-09`, `CU-10` y `CU-13`; texto `"Sistema externo"` normalizado y eliminado cualquier `"Pendiente en TicketService"`.

3. **Diagrama de Clases — Vista Lógica (`06_Diagrama_Clases_Dominio`):**
   - **Tipos de dominio vs. SQL:** Tipos del dominio (`long`, `BigDecimal`, `int`, `Instant`, `LocalDate`, `boolean`, `UUID`) con visibilidad privada (`-`) en atributos y pública (`+`) en operaciones.
   - **Sin claves foráneas redundantes y con composición:** Eliminación de FKs duplicadas donde ya existe asociación UML; composición (`*--`) en ciclos de vida dependientes y estereotipo `«enumeration»` en los 8 catálogos ubicados en el cuadrante inferior derecho.
   - **Enrutamiento ortogonal sin cruces:** Reacomodo en malla de 4 columnas y rutas `TREE=OS` dedicadas para que ningún conector cruce cajas de clases.
   - **Entidades enriquecidas:** Atributos de `db/init/01..05.sql` (`phone`, `birthDate`, `acceptedTermsAt`, `taxId`, `businessName`, `maxCapacity`, `doorsOpenAt`, `endsAt`, `ageRestriction`, `lineup`, `subtotal`, `serviceFee`, `taxAmount`, `checkoutSessionId`, `accessGate`).

4. **Diagrama de Componentes — Vista de Implementación (`07_Diagrama_Componentes`):**
   - **Arquitectura en capas arriba → abajo (referencia *musa.* pág. 29):** Clientes arriba → `API Gateway (:8080)` → 5 microservicios en fila horizontal → 5 esquemas MySQL debajo → externos/almacenamiento abajo.
   - **Interfaces UML 2.5:** Lollipops (`ProvidedInterface`) en el Gateway y los 5 microservicios y socket (`RequiredInterface` `Checkout API`) en `PurchaseService`, con carriles internos `X-Internal-Token` sin superposición de etiquetas.
   - **Alcance real:** `TicketService (:3005)` operativo conectado a `tickethub_ticket` y `MinIO tickets-qr`; App Escritorio JavaFX 21 para `BUYER`, `ORGANIZER` y `ADMIN`.

5. **Diagramas de Secuencia — Vista de Procesos (`08`–`12`):**
   - **Fragmentos combinados nativos UML 2.5 (`alt`, `opt`, `loop`):** Corrección de `InteractionFragment.Subtype` (`0=alt`, `1=opt`, `4=loop`) para eliminar etiquetas duplicadas (`alt loop`, `alt alt`) y adición de operandos con `Partitions` y divisores horizontales discontinuos por cada rama.
   - **Mensajes sin `()` residuales:** Nombres de llamada y respuesta terminados en firma `(...)` limpia y pasillo izquierdo despejado entre el actor y la aplicación cliente para las guardas `[condición]`.
   - **CU-08 actualizado:** Flujo de **Stripe Checkout Session** desde el servidor (`POST /purchases/checkout-session` → pago en `checkout.stripe.com` → polling `/verify` → `InventoryService confirm-sale` → `TicketService /internal/tickets/issue`).

6. **Diagrama de Despliegue (`13_Diagrama_Despliegue_Azure`):**
   - Infraestructura real en **VM Linux Azure (`172.178.124.159`)** con Docker Compose (`gateway :8080` + 5 microservicios + MySQL + MinIO + Mailpit), CI/CD GitHub Actions (`deploy-azure.sh` vía SSH), clientes JavaFX/Android y Stripe Cloud ubicado en el carril superior para evitar cruces sobre los títulos internos.

7. **Modelo de Datos ER (`14`–`19`):**
   - Tablas y columnas sincronizadas con `db/init/01-identity.sql` a `05-ticket.sql`, marcando explícitamente `PK`, orden de columnas (`Pos`), tipos `DATETIME` sin paréntesis vacíos, cálculo dinámico de altura por tabla y enrutamiento ortogonal en `19_ER_Completo_TicketHub` para evitar solapamientos.
