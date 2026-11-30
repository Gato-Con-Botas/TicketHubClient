const API_BASE = process.env.TICKETHUB_API_URL ?? 'http://localhost:8080/api/v1';
const MAILPIT_BASE = process.env.MAILPIT_URL ?? 'http://localhost:8025';

async function api(method, path, body, token) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers['Authorization'] = `Bearer ${token}`;

  const res = await fetch(`${API_BASE}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  const data = text ? JSON.parse(text) : {};
  return { status: res.status, data };
}

async function login(email, password) {
  const { status, data } = await api('POST', '/auth/login', { email, password });
  if (status !== 200) {
    throw new Error(`Login falló para ${email} (${status}): ${JSON.stringify(data)}`);
  }
  return data;
}

async function waitForTempPasswordFromMailpit(targetEmail, retries = 15) {
  for (let i = 0; i < retries; i++) {
    const res = await fetch(`${MAILPIT_BASE}/api/v1/messages`);
    if (res.ok) {
      const list = await res.json();
      const match = (list.messages ?? []).find((m) =>
        (m.To ?? []).some((t) => t.Address?.toLowerCase() === targetEmail.toLowerCase()),
      );
      if (match) {
        const msgRes = await fetch(`${MAILPIT_BASE}/api/v1/message/${match.ID}`);
        const msg = await msgRes.json();
        const text = msg.Text ?? msg.Snippet ?? '';
        const pwdMatch = text.match(/Contrase(?:ña|na)\s+temporal:\s*(\S+)/i);
        if (pwdMatch) return pwdMatch[1].trim();
      }
    }
    await new Promise((r) => setTimeout(r, 800));
  }
  throw new Error(`No se encontró contraseña temporal en Mailpit para ${targetEmail}`);
}

async function ensureOrganizer(adminToken) {
  const email = 'organizador@tickethub.local';
  const finalPass = 'Org12345!';

  const res = await api(
    'POST',
    '/admin/organizers',
    {
      name: 'Carlos Méndez',
      email,
      organizationName: 'Producciones CyberLeek S.A.',
    },
    adminToken,
  );

  if (res.status === 201) {
    const tempPass = await waitForTempPasswordFromMailpit(email);
    const auth = await login(email, tempPass);
    const ch = await api(
      'PUT',
      '/users/me/password',
      {
        currentPassword: tempPass,
        newPassword: finalPass,
        refreshToken: auth.refreshToken,
      },
      auth.accessToken,
    );
    if (ch.status !== 204) {
      throw new Error(`Error cambiando password de organizador: ${JSON.stringify(ch)}`);
    }
    console.log(`Organizador creado y activado: ${email}`);
    return await login(email, finalPass);
  }

  if (res.status === 409) {
    console.log(`Organizador ya existía: ${email}`);
    return await login(email, finalPass);
  }

  throw new Error(`Error creando organizador (${res.status}): ${JSON.stringify(res.data)}`);
}

async function ensureStaff(orgToken) {
  const email = 'staff@tickethub.local';
  const finalPass = 'Staff1234!';

  const res = await api(
    'POST',
    '/organizer/staff',
    {
      name: 'Luis Pérez',
      email,
    },
    orgToken,
  );

  if (res.status === 201) {
    const tempPass = await waitForTempPasswordFromMailpit(email);
    const auth = await login(email, tempPass);
    const ch = await api(
      'PUT',
      '/users/me/password',
      {
        currentPassword: tempPass,
        newPassword: finalPass,
        refreshToken: auth.refreshToken,
      },
      auth.accessToken,
    );
    if (ch.status !== 204) {
      throw new Error(`Error cambiando password de staff: ${JSON.stringify(ch)}`);
    }
    console.log(`Staff creado y activado: ${email}`);
    return auth.user.id;
  }

  if (res.status === 409) {
    const auth = await login(email, finalPass);
    console.log(`Staff ya existía: ${email} (id=${auth.user.id})`);
    return auth.user.id;
  }

  throw new Error(`Error creando staff (${res.status}): ${JSON.stringify(res.data)}`);
}

async function ensureBuyer() {
  const email = 'comprador@tickethub.local';
  const pass = 'Buyer1234!';

  const res = await api('POST', '/auth/register', {
    name: 'Ana López',
    email,
    password: pass,
  });

  if (res.status === 201) {
    console.log(`Comprador creado: ${email}`);
    return;
  }
  if (res.status === 409) {
    console.log(`Comprador ya existía: ${email}`);
    return;
  }
  throw new Error(`Error registrando comprador (${res.status}): ${JSON.stringify(res.data)}`);
}

async function ensureVenues(orgToken) {
  const desired = [
    { name: 'Auditorio Telmex', address: 'Av. Obreros de Cananea 1500', city: 'Zapopan' },
    { name: 'Estadio GNP Seguros', address: 'Viaducto Río de la Piedad s/n', city: 'Ciudad de México' },
    { name: 'Arena Monterrey', address: 'Av. Francisco I. Madero 2500', city: 'Monterrey' },
    { name: 'Teatro Diana', address: 'Av. 16 de Septiembre 710', city: 'Guadalajara' },
  ];

  const existingRes = await api('GET', '/venues?page=1&pageSize=100', undefined, orgToken);
  if (existingRes.status !== 200) {
    throw new Error(`No se pudieron listar recintos: ${JSON.stringify(existingRes)}`);
  }

  const byName = new Map();
  for (const v of existingRes.data.items ?? []) {
    byName.set(v.name, v.id);
  }

  for (const v of desired) {
    if (byName.has(v.name)) continue;
    const created = await api('POST', '/venues', v, orgToken);
    if (created.status !== 201) {
      throw new Error(`Error creando recinto ${v.name}: ${JSON.stringify(created)}`);
    }
    byName.set(v.name, created.data.id);
    console.log(`Recinto creado: ${v.name} (id=${created.data.id})`);
  }

  return byName;
}

async function ensureEvents(orgToken, venuesByName, staffUserId) {
  const desiredEvents = [
    {
      title: 'Noche de Rock Nacional',
      description: 'Concierto especial con las mejores bandas de rock en español en vivo.',
      category: 'CONCERT',
      venueName: 'Auditorio Telmex',
      startsAt: '2027-05-15T02:00:00Z',
      publish: true,
      zones: [
        {
          name: 'VIP',
          type: 'NUMBERED',
          price: '2500.00',
          capacity: 30,
          rows: [
            { rowLabel: 'A', seatCount: 10 },
            { rowLabel: 'B', seatCount: 10 },
            { rowLabel: 'C', seatCount: 10 },
          ],
        },
        {
          name: 'Preferente',
          type: 'NUMBERED',
          price: '1400.00',
          capacity: 40,
          rows: [
            { rowLabel: 'D', seatCount: 10 },
            { rowLabel: 'E', seatCount: 10 },
            { rowLabel: 'F', seatCount: 10 },
            { rowLabel: 'G', seatCount: 10 },
          ],
        },
        { name: 'General', type: 'GENERAL', price: '750.00', capacity: 500 },
      ],
    },
    {
      title: 'Festival Electrónico Horizonte',
      description: 'Dos escenarios con DJs internacionales, visuales láser y zona gastronómica.',
      category: 'FESTIVAL',
      venueName: 'Estadio GNP Seguros',
      startsAt: '2027-06-20T01:00:00Z',
      publish: true,
      zones: [
        {
          name: 'Palco VIP',
          type: 'NUMBERED',
          price: '3200.00',
          capacity: 20,
          rows: [
            { rowLabel: 'A', seatCount: 10 },
            { rowLabel: 'B', seatCount: 10 },
          ],
        },
        { name: 'General Pista', type: 'GENERAL', price: '1200.00', capacity: 1000 },
      ],
    },
    {
      title: 'Orquesta Sinfónica: Clásicos del Cine',
      description: 'Recital sinfónico interpretando las bandas sonoras más icónicas del séptimo arte.',
      category: 'RECITAL',
      venueName: 'Teatro Diana',
      startsAt: '2027-07-10T01:30:00Z',
      publish: true,
      zones: [
        {
          name: 'Luneta',
          type: 'NUMBERED',
          price: '950.00',
          capacity: 30,
          rows: [
            { rowLabel: 'A', seatCount: 10 },
            { rowLabel: 'B', seatCount: 10 },
            { rowLabel: 'C', seatCount: 10 },
          ],
        },
        {
          name: 'Balcón',
          type: 'NUMBERED',
          price: '550.00',
          capacity: 20,
          rows: [
            { rowLabel: 'D', seatCount: 10 },
            { rowLabel: 'E', seatCount: 10 },
          ],
        },
      ],
    },
    {
      title: 'El Fantasma del Teatro',
      description: 'Puesta en escena clásica de misterio y música en vivo.',
      category: 'THEATER',
      venueName: 'Teatro Diana',
      startsAt: '2027-08-05T02:00:00Z',
      publish: true,
      zones: [
        {
          name: 'Platea',
          type: 'NUMBERED',
          price: '1100.00',
          capacity: 24,
          rows: [
            { rowLabel: 'A', seatCount: 8 },
            { rowLabel: 'B', seatCount: 8 },
            { rowLabel: 'C', seatCount: 8 },
          ],
        },
        { name: 'Galería', type: 'GENERAL', price: '450.00', capacity: 150 },
      ],
    },
    {
      title: 'Final Nacional de Básquetbol',
      description: 'Juego decisivo por el campeonato de la liga profesional.',
      category: 'SPORTS',
      venueName: 'Arena Monterrey',
      startsAt: '2027-09-12T00:00:00Z',
      publish: true,
      zones: [
        {
          name: 'Cancha',
          type: 'NUMBERED',
          price: '1800.00',
          capacity: 20,
          rows: [
            { rowLabel: 'A', seatCount: 10 },
            { rowLabel: 'B', seatCount: 10 },
          ],
        },
        { name: 'Grada General', type: 'GENERAL', price: '600.00', capacity: 800 },
      ],
    },
    {
      title: 'Gala Acústica de Invierno (Borrador)',
      description: 'Evento en preparación para demostrar edición y publicación del organizador.',
      category: 'CONCERT',
      venueName: 'Auditorio Telmex',
      startsAt: '2027-11-20T02:00:00Z',
      publish: false,
      zones: [{ name: 'Acústica General', type: 'GENERAL', price: '850.00', capacity: 200 }],
    },
  ];

  const existingRes = await api('GET', '/organizer/events?page=1&pageSize=100', undefined, orgToken);
  if (existingRes.status !== 200) {
    throw new Error(`Error listando eventos del organizador: ${JSON.stringify(existingRes)}`);
  }

  const byTitle = new Map();
  for (const ev of existingRes.data.items ?? []) {
    byTitle.set(ev.title, ev);
  }

  for (const spec of desiredEvents) {
    let event = byTitle.get(spec.title);
    if (!event) {
      const venueId = venuesByName.get(spec.venueName);
      const created = await api(
        'POST',
        '/events',
        {
          venueId,
          title: spec.title,
          description: spec.description,
          category: spec.category,
          startsAt: spec.startsAt,
        },
        orgToken,
      );
      if (created.status !== 201) {
        throw new Error(`Error creando evento ${spec.title}: ${JSON.stringify(created)}`);
      }
      event = created.data;
      console.log(`Evento creado: ${event.title} (id=${event.id})`);

      for (const z of spec.zones) {
        const zRes = await api(
          'POST',
          `/events/${event.id}/zones`,
          {
            name: z.name,
            type: z.type,
            price: z.price,
            capacity: z.capacity,
          },
          orgToken,
        );
        if (zRes.status !== 201) {
          throw new Error(`Error creando zona ${z.name}: ${JSON.stringify(zRes)}`);
        }
        const zone = zRes.data;
        if (z.type === 'NUMBERED' && z.rows) {
          const sRes = await api('POST', `/zones/${zone.id}/seats`, { rows: z.rows }, orgToken);
          if (sRes.status !== 201) {
            throw new Error(`Error generando asientos zona ${z.name}: ${JSON.stringify(sRes)}`);
          }
        }
      }

      if (spec.publish) {
        const pubRes = await api(
          'PATCH',
          `/events/${event.id}/status`,
          { status: 'PUBLISHED' },
          orgToken,
        );
        if (pubRes.status !== 200) {
          throw new Error(`Error publicando evento ${event.title}: ${JSON.stringify(pubRes)}`);
        }
        event.status = 'PUBLISHED';
        console.log(`Evento publicado: ${event.title}`);
      }
    } else {
      console.log(`Evento ya existía: ${event.title} (id=${event.id}, status=${event.status})`);
    }

    if (spec.publish) {
      const assignRes = await api(
        'PUT',
        `/events/${event.id}/staff/${staffUserId}`,
        undefined,
        orgToken,
      );
      if (assignRes.status !== 200) {
        throw new Error(`Error asignando staff a evento ${event.id}: ${JSON.stringify(assignRes)}`);
      }
    }
  }
}

async function main() {
  console.log(`Conectando a TicketHub API en ${API_BASE}...`);
  const health = await api('GET', '/health');
  console.log('Health:', JSON.stringify(health.data));

  const adminAuth = await login('admin@tickethub.local', 'Admin1234!');
  const orgAuth = await ensureOrganizer(adminAuth.accessToken);
  const staffUserId = await ensureStaff(orgAuth.accessToken);
  await ensureBuyer();

  const venuesByName = await ensureVenues(orgAuth.accessToken);
  await ensureEvents(orgAuth.accessToken, venuesByName, staffUserId);

  const publicEvents = await api('GET', '/events?page=1&pageSize=20');
  console.log(`Total eventos publicados visibles en catálogo: ${publicEvents.data.totalItems}`);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
