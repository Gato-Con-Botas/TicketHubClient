/**
 * TicketHub - Generador Completo de Diagramas UML 2.5 y Modelo Entidad-Relacion
 * Compatible con Sparx Systems Enterprise Architect 15.2+ (Motor JScript ES3/ES5).
 *
 * Referencias de notacion aplicadas:
 *   - ProyectoFinal_USI.pdf (musa.) pags. 5, 22-49
 *   - Especificacion UML 2.5 (https://www.uml-diagrams.org/)
 *   - Arquitectura desplegada en Azure VM (172.178.124.159), CI/CD GitHub Actions,
 *     TicketService (:3005), Stripe Checkout Sessions, JavaFX 21 y Android Kotlin.
 *
 * Como ejecutar dentro de Enterprise Architect:
 *   1. Abre o crea un proyecto en Enterprise Architect (.eapx / .qea).
 *   2. Specialize > Tools > Scripting (Alt+F10) > New Script > JScript.
 *   3. Pega el contenido de este archivo y presiona Run (Play).
 *
 * Salida:
 *   - Crea el paquete "TicketHub_UML_Azure" con 7 subpaquetes y 19 diagramas.
 *   - Exporta los 19 PNGs en C:\Users\Hi-ya\IdeaProjects\TicketHubClient\docs\uml\exports\
 */

var EXPORT_DIR = "C:\\Users\\Hi-ya\\IdeaProjects\\TicketHubClient\\docs\\uml\\exports";
var ROOT_PACKAGE_NAME = "TicketHub_UML_Azure";
var DEFAULT_EAPX = "C:\\Users\\Hi-ya\\IdeaProjects\\TicketHubClient\\docs\\uml\\TicketHub_UML_Azure.eapx";
var exportedCount = 0;

function log(msg) {
    if (typeof Session !== "undefined") {
        Session.Output(msg);
    } else if (typeof WScript !== "undefined") {
        WScript.Echo(msg);
    }
}

function ensureDirectory(path) {
    var fso = new ActiveXObject("Scripting.FileSystemObject");
    var parts = path.split("\\");
    var current = parts[0];
    for (var i = 1; i < parts.length; i++) {
        current += "\\" + parts[i];
        if (!fso.FolderExists(current)) {
            fso.CreateFolder(current);
        }
    }
}

function removeExistingPackage(parentPkg, name) {
    parentPkg.Packages.Refresh();
    for (var i = parentPkg.Packages.Count - 1; i >= 0; i--) {
        var p = parentPkg.Packages.GetAt(i);
        if (p.Name == name) {
            parentPkg.Packages.DeleteAt(i, false);
        }
    }
    parentPkg.Packages.Refresh();
}

function addPkg(parentPkg, name) {
    var p = parentPkg.Packages.AddNew(name, "");
    p.Update();
    parentPkg.Packages.Refresh();
    return p;
}

function addDiagram(pkg, name, type, notes) {
    var d = pkg.Diagrams.AddNew(name, type);
    d.ShowDetails = 0;
    if (notes) {
        d.Notes = notes;
    }
    d.Update();
    pkg.Diagrams.Refresh();
    return d;
}

function addEl(pkg, name, type, stereotype, notes) {
    var el = pkg.Elements.AddNew(name, type);
    if (stereotype) {
        el.Stereotype = stereotype;
    }
    if (notes) {
        el.Notes = notes;
    }
    el.Update();
    pkg.Elements.Refresh();
    return el;
}

function place(diagram, element, x, y, w, h, seqOrder, styleStr) {
    var coords = "l=" + x + ";r=" + (x + w) + ";t=" + (-y) + ";b=" + (-(y + h)) + ";";
    var dobj = diagram.DiagramObjects.AddNew(coords, styleStr ? styleStr : "");
    dobj.ElementID = element.ElementID;
    if (seqOrder) {
        dobj.Sequence = seqOrder;
    }
    dobj.Update();
    diagram.DiagramObjects.Refresh();
    return dobj;
}

function connect(src, dst, type, name, stereotype, direction, srcCard, dstCard, aggregationSrc) {
    var c = src.Connectors.AddNew(name ? name : "", type);
    c.SupplierID = dst.ElementID;
    if (stereotype) {
        c.Stereotype = stereotype;
    }
    if (direction) {
        c.Direction = direction;
    }
    if (srcCard) {
        c.ClientEnd.Cardinality = srcCard;
    }
    if (dstCard) {
        c.SupplierEnd.Cardinality = dstCard;
    }
    if (aggregationSrc) {
        c.ClientEnd.Aggregation = aggregationSrc;
    }
    c.Update();
    src.Connectors.Refresh();
    return c;
}

function routeLink(diagram, conn, waypointsStr, lineStyle) {
    diagram.Update();
    Repository.ReloadDiagram(diagram.DiagramID);
    var target = null;
    for (var i = 0; i < diagram.DiagramLinks.Count; i++) {
        var existing = diagram.DiagramLinks.GetAt(i);
        if (existing.ConnectorID == conn.ConnectorID) {
            target = existing;
            break;
        }
    }
    if (!target) {
        target = diagram.DiagramLinks.AddNew("", "");
        target.ConnectorID = conn.ConnectorID;
    }
    target.Style = lineStyle ? lineStyle : "Mode=3;TREE=OS;";
    if (waypointsStr) {
        target.Path = waypointsStr;
    }
    target.Update();
    diagram.DiagramLinks.Refresh();
    return target;
}

function routeAllOrthogonal(diagram, lineStyle) {
    diagram.Update();
    Repository.ReloadDiagram(diagram.DiagramID);
    var styleVal = lineStyle ? lineStyle : "Mode=3;TREE=OS;";
    for (var i = 0; i < diagram.DiagramLinks.Count; i++) {
        var dl = diagram.DiagramLinks.GetAt(i);
        if (!dl.Style || dl.Style.indexOf("TREE=") < 0) {
            dl.Style = styleVal;
            dl.Update();
        }
    }
    diagram.DiagramLinks.Refresh();
}

function addAttr(cls, name, type, posIdx, visibility) {
    var a = cls.Attributes.AddNew(name, type);
    a.Visibility = visibility ? visibility : "Private";
    if (typeof posIdx === "number") {
        a.Pos = posIdx;
    }
    a.Update();
    cls.Attributes.Refresh();
    return a;
}

function addOp(cls, name, returnType, params, posIdx, visibility) {
    var m = cls.Methods.AddNew(name, returnType ? returnType : "void");
    m.Visibility = visibility ? visibility : "Public";
    if (typeof posIdx === "number") {
        m.Pos = posIdx;
    }
    m.Update();
    if (params && params.length > 0) {
        for (var i = 0; i < params.length; i++) {
            var prm = m.Parameters.AddNew(params[i].name, params[i].type);
            prm.Update();
        }
        m.Parameters.Refresh();
        m.Update();
    }
    cls.Methods.Refresh();
    return m;
}

function addEnumLiteral(enumEl, literalName, posIdx) {
    var a = enumEl.Attributes.AddNew(literalName, "");
    a.Visibility = "Public";
    if (typeof posIdx === "number") {
        a.Pos = posIdx;
    }
    a.Update();
    enumEl.Attributes.Refresh();
    return a;
}

var tableMeta = {};

function addTable(pkg, tableName, notes) {
    var t = pkg.Elements.AddNew(tableName, "Class");
    t.Stereotype = "table";
    if (notes) {
        t.Notes = notes;
    }
    t.Update();
    pkg.Elements.Refresh();
    tableMeta[t.ElementID] = { cols: 0, ops: 0 };
    return t;
}

function addCol(tbl, name, sqlType, isNotNull, isPk) {
    var meta = tableMeta[tbl.ElementID] ? tableMeta[tbl.ElementID] : (tableMeta[tbl.ElementID] = { cols: 0, ops: 0 });
    var c = tbl.Attributes.AddNew(name, sqlType);
    c.Stereotype = "column";
    c.IsOrdered = !!isPk;
    c.AllowDuplicates = !isPk;
    c.Pos = meta.cols;
    meta.cols = meta.cols + 1;
    if (isNotNull) {
        c.LowerBound = "1";
    }
    c.Update();
    tbl.Attributes.Refresh();
    return c;
}

function addConstraint(tbl, name, stereotype, colNames) {
    var meta = tableMeta[tbl.ElementID] ? tableMeta[tbl.ElementID] : (tableMeta[tbl.ElementID] = { cols: 0, ops: 0 });
    var m = tbl.Methods.AddNew(name, "");
    m.Stereotype = stereotype;
    m.Pos = meta.ops;
    meta.ops = meta.ops + 1;
    m.Update();
    for (var i = 0; i < colNames.length; i++) {
        var p = m.Parameters.AddNew(colNames[i], "");
        p.Update();
    }
    m.Parameters.Refresh();
    m.Update();
    tbl.Methods.Refresh();
    return m;
}

function addFk(childTbl, parentTbl, fkName, childCol, childCard, parentCard) {
    addConstraint(childTbl, fkName, "FK", [childCol]);
    var c = childTbl.Connectors.AddNew(fkName, "Association");
    c.SupplierID = parentTbl.ElementID;
    c.Stereotype = "FK";
    c.Direction = "Source -> Destination";
    c.ClientEnd.Cardinality = childCard ? childCard : "0..*";
    c.SupplierEnd.Cardinality = parentCard ? parentCard : "1";
    c.Update();
    childTbl.Connectors.Refresh();
    return c;
}

function tableHeight(tbl) {
    var meta = tableMeta[tbl.ElementID] ? tableMeta[tbl.ElementID] : { cols: 0, ops: 0 };
    return 90 + (meta.cols * 17) + (meta.ops * 22);
}

function seqMsg(seqNo, src, dst, text, isReturn) {
    var c = src.Connectors.AddNew(text, "Sequence");
    c.SupplierID = dst.ElementID;
    c.SequenceNo = seqNo;
    c.Update();
    src.Connectors.Refresh();
    if (isReturn) {
        try {
            Repository.Execute("UPDATE t_connector SET PDATA4 = '1' WHERE Connector_ID = " + c.ConnectorID);
        } catch (e) {}
    }
    return c;
}

/**
 * Crea un Combined Fragment UML 2.5 con Subtype nativo de EA:
 *   subtypeInt: 0 = alt, 1 = opt, 2 = break, 3 = par, 4 = loop
 *   operands: [{ guard: "texto sin corchetes", size: altoPx }, ...]
 */
function addFragment(pkg, diagram, subtypeInt, x, y, w, h, operands) {
    var f = pkg.Elements.AddNew("", "InteractionFragment");
    f.Subtype = subtypeInt;
    f.Update();
    if (operands && operands.length > 0) {
        for (var i = 0; i < operands.length; i++) {
            var part = f.Partitions.AddNew(operands[i].guard, "");
            if (operands[i].size) {
                part.Size = operands[i].size;
            }
        }
    }
    f.Update();
    pkg.Elements.Refresh();
    place(diagram, f, x, y, w, h, 90);
    return f;
}

function addPortInterface(comp, name, kind, diagram, x, y) {
    var emb = comp.EmbeddedElements.AddNew(name, kind);
    emb.Update();
    comp.EmbeddedElements.Refresh();
    place(diagram, emb, x, y, 16, 16, 1);
    return emb;
}

function exportPng(diagram, fileName) {
    diagram.Update();
    Repository.ReloadDiagram(diagram.DiagramID);
    var project = Repository.GetProjectInterface();
    var fullPath = EXPORT_DIR + "\\" + fileName;
    var ok = project.PutDiagramImageToFile(diagram.DiagramGUID, fullPath, 1);
    Repository.CloseDiagram(diagram.DiagramID);
    if (ok) {
        exportedCount++;
        log("  [OK] Exportado: " + fullPath);
    } else {
        log("  [ERROR] No se pudo exportar: " + fullPath);
    }
}

/* =========================================================================
 * 1. DIAGRAMA DE CONTEXTO (Seccion 2.1 - Estilo musa. pag. 5)
 * ========================================================================= */
function buildContextDiagram(rootPkg) {
    var pkg = addPkg(rootPkg, "01_Contexto");
    var d = addDiagram(pkg, "01_Diagrama_Contexto_TicketHub", "Logical",
        "Diagrama de Contexto de TicketHub desplegado en Azure VM (172.178.124.159).");

    var sys = addEl(pkg, "TicketHub\nPlataforma Distribuida de Boletos\n(API Gateway + 5 Microservicios en Azure)", "UseCase", null,
        "Nucleo del sistema desplegado en Azure VM.");

    // Rectangulos limpios sin compartimentos ni estereotipos invasivos (estilo musa. pag. 5)
    var buyer = addEl(pkg, "Comprador (BUYER)\nApp M\u00f3vil / App Escritorio", "Class");
    var staff = addEl(pkg, "Personal de Evento (STAFF)\nApp M\u00f3vil Android", "Class");
    var org = addEl(pkg, "Organizador (ORGANIZER)\nApp Escritorio JavaFX", "Class");
    var admin = addEl(pkg, "Administrador (ADMIN)\nApp Escritorio JavaFX", "Class");

    var stripe = addEl(pkg, "Stripe Checkout API\ncheckout.stripe.com\n(Sistema externo)", "Class");
    var mailpit = addEl(pkg, "Mailpit SMTP\n(:1025 / :8025)\n(Sistema externo)", "Class");
    var minio = addEl(pkg, "MinIO Object Storage\n(posters / tickets-qr)\n(Sistema externo)", "Class");

    place(d, sys, 500, 250, 320, 145, 1);

    place(d, buyer, 40, 50, 240, 80, 1);
    place(d, staff, 40, 210, 240, 80, 1);
    place(d, org, 40, 370, 240, 80, 1);
    place(d, admin, 540, 500, 240, 80, 1);

    place(d, stripe, 1020, 70, 240, 85, 1);
    place(d, mailpit, 1020, 245, 240, 85, 1);
    place(d, minio, 1020, 420, 240, 85, 1);

    // Flujos direccionales ordenados Origen -> Destino con carriles dedicados sin cruces
    var c1 = connect(buyer, sys, "Association", "Registro, reserva y compra", "", "Source -> Destination");
    var c2 = connect(sys, buyer, "Association", "Cartelera, checkoutUrl, QR y PDF", "", "Source -> Destination");
    routeLink(d, c1, "395:-72;395:-268;", "Mode=3;TREE=OS;");
    routeLink(d, c2, "460:-295;345:-295;345:-108;", "Mode=3;TREE=OS;");

    var c3 = connect(staff, sys, "Association", "Login y token QR escaneado", "", "Source -> Destination");
    var c4 = connect(sys, staff, "Association", "Validaci\u00f3n (VALID / USED)", "", "Source -> Destination");
    routeLink(d, c3, "395:-228;395:-290;", "Mode=3;TREE=OS;");
    routeLink(d, c4, "475:-350;335:-350;335:-275;", "Mode=3;TREE=OS;");

    var c5 = connect(org, sys, "Association", "Recintos, eventos, zonas y staff", "", "Source -> Destination");
    var c6 = connect(sys, org, "Association", "Estado de eventos y reporte de ventas", "", "Source -> Destination");
    routeLink(d, c5, "395:-390;395:-360;", "Mode=3;TREE=OS;");
    routeLink(d, c6, "550:-430;350:-430;", "Mode=3;TREE=OS;");

    var c7 = connect(admin, sys, "Association", "Alta de organizadores y cuentas", "", "Source -> Destination");
    var c8 = connect(sys, admin, "Association", "Resumen operativo y cat\u00e1logo global", "", "Source -> Destination");
    routeLink(d, c7, "600:-450;", "Mode=3;TREE=OS;");
    routeLink(d, c8, "725:-450;", "Mode=3;TREE=OS;");

    var c9 = connect(sys, stripe, "Association", "Crear y verificar Checkout Session", "", "Source -> Destination");
    var c10 = connect(stripe, sys, "Association", "Estado paid y payment_intent", "", "Source -> Destination");
    routeLink(d, c9, "895:-268;895:-88;", "Mode=3;TREE=OS;");
    routeLink(d, c10, "955:-132;955:-272;", "Mode=3;TREE=OS;");

    var c11 = connect(sys, mailpit, "Association", "Credenciales temporales SMTP", "", "Source -> Destination");
    routeLink(d, c11, "920:-288;", "Mode=3;TREE=OS;");

    var c12 = connect(sys, minio, "Association", "Posters de eventos y QR PNG", "", "Source -> Destination");
    routeLink(d, c12, "895:-360;895:-462;", "Mode=3;TREE=OS;");

    exportPng(d, "01_Diagrama_Contexto_TicketHub.png");
}

/* =========================================================================
 * 2. VISTA DE CASOS DE USO (4 Diagramas UML 2.5 - Seccion 3.1)
 * ========================================================================= */
function buildUseCaseDiagrams(rootPkg) {
    var pkg = addPkg(rootPkg, "02_Casos_de_Uso");

    // --- 2A: IdentityService ---
    var d1 = addDiagram(pkg, "02_CU_IdentityService", "Use Case", "UML 2.5: IdentityService (:3001)");
    var b1 = addEl(pkg, "IdentityService (:3001)", "Boundary");
    var aBuyer1 = addEl(pkg, "Comprador (BUYER)", "Actor");
    var aOrg1 = addEl(pkg, "Organizador (ORGANIZER)", "Actor");
    var aStaff1 = addEl(pkg, "Personal de Evento (STAFF)", "Actor");
    var aAdmin1 = addEl(pkg, "Administrador (ADMIN)", "Actor");

    var cu01 = addEl(pkg, "CU-01 Registrar cuenta", "UseCase");
    var cu02 = addEl(pkg, "CU-02 Iniciar sesi\u00f3n\n(JWT + Refresh / Logout)", "UseCase");
    var cu14 = addEl(pkg, "CU-14 Gestionar usuarios", "UseCase");
    var cu15a = addEl(pkg, "CU-15a Registrar organizador", "UseCase");
    var cu15b = addEl(pkg, "CU-15b Registrar personal (STAFF)", "UseCase");

    place(d1, b1, 270, 30, 480, 500, 100);
    place(d1, aBuyer1, 65, 70, 50, 90, 1);
    place(d1, aStaff1, 65, 225, 50, 90, 1);
    place(d1, aOrg1, 65, 380, 50, 90, 1);
    place(d1, aAdmin1, 845, 225, 50, 90, 1);

    place(d1, cu01, 385, 70, 250, 68, 1);
    place(d1, cu02, 385, 160, 250, 74, 1);
    place(d1, cu15b, 385, 255, 250, 68, 1);
    place(d1, cu14, 385, 345, 250, 68, 1);
    place(d1, cu15a, 385, 435, 250, 68, 1);

    connect(aBuyer1, cu01, "Association", "", "", "Unspecified");
    connect(aBuyer1, cu02, "Association", "", "", "Unspecified");
    connect(aStaff1, cu02, "Association", "", "", "Unspecified");
    connect(aOrg1, cu02, "Association", "", "", "Unspecified");
    connect(aOrg1, cu15b, "Association", "", "", "Unspecified");
    connect(aAdmin1, cu02, "Association", "", "", "Unspecified");
    connect(aAdmin1, cu14, "Association", "", "", "Unspecified");
    connect(aAdmin1, cu15a, "Association", "", "", "Unspecified");
    exportPng(d1, "02_CU_IdentityService.png");

    // --- 2B: CatalogService ---
    var d2 = addDiagram(pkg, "03_CU_CatalogService", "Use Case", "UML 2.5: CatalogService (:3002)");
    var b2 = addEl(pkg, "CatalogService (:3002)", "Boundary");
    var aBuyer2 = addEl(pkg, "Comprador / P\u00fablico", "Actor");
    var aOrg2 = addEl(pkg, "Organizador (ORGANIZER)", "Actor");
    var aAdmin2 = addEl(pkg, "Administrador (ADMIN)", "Actor");

    var cu03 = addEl(pkg, "CU-03 Consultar eventos", "UseCase");
    var cu04 = addEl(pkg, "CU-04 Consultar detalle\nde evento", "UseCase");
    var cu12 = addEl(pkg, "CU-12 Gestionar eventos\n(Recintos, P\u00f3ster, Staff)", "UseCase");
    var cu16 = addEl(pkg, "CU-16 Consultar cat\u00e1logo\nadministrativo", "UseCase");

    place(d2, b2, 260, 30, 480, 450, 100);
    place(d2, aBuyer2, 65, 95, 50, 90, 1);
    place(d2, aOrg2, 65, 285, 50, 90, 1);
    place(d2, aAdmin2, 835, 365, 50, 90, 1);

    place(d2, cu03, 375, 65, 250, 68, 1);
    place(d2, cu04, 375, 175, 250, 74, 1);
    place(d2, cu12, 375, 280, 250, 78, 1);
    place(d2, cu16, 375, 385, 250, 74, 1);

    connect(aBuyer2, cu03, "Association", "", "", "Unspecified");
    connect(aBuyer2, cu04, "Association", "", "", "Unspecified");
    connect(aOrg2, cu12, "Association", "", "", "Unspecified");
    connect(aAdmin2, cu16, "Association", "", "", "Unspecified");
    connect(cu04, cu03, "Dependency", "", "extend", "Source -> Destination");
    exportPng(d2, "03_CU_CatalogService.png");

    // --- 2C: InventoryService ---
    var d3 = addDiagram(pkg, "04_CU_InventoryService", "Use Case", "UML 2.5: InventoryService (:3003)");
    var b3 = addEl(pkg, "InventoryService (:3003)", "Boundary");
    var aBuyer3 = addEl(pkg, "Comprador (BUYER)", "Actor");

    var cu05 = addEl(pkg, "CU-05 Consultar disponibilidad\nde asientos", "UseCase");
    var cu06 = addEl(pkg, "CU-06 Reservar asiento", "UseCase");
    var cu07 = addEl(pkg, "CU-07 Cancelar reserva", "UseCase");

    place(d3, b3, 260, 30, 480, 380, 100);
    place(d3, aBuyer3, 65, 170, 50, 90, 1);
    place(d3, cu05, 370, 65, 260, 76, 1);
    place(d3, cu06, 370, 185, 260, 72, 1);
    place(d3, cu07, 370, 300, 260, 72, 1);

    connect(aBuyer3, cu05, "Association", "", "", "Unspecified");
    connect(aBuyer3, cu06, "Association", "", "", "Unspecified");
    connect(aBuyer3, cu07, "Association", "", "", "Unspecified");
    connect(cu06, cu05, "Dependency", "", "include", "Source -> Destination");
    connect(cu07, cu06, "Dependency", "", "extend", "Source -> Destination");
    exportPng(d3, "04_CU_InventoryService.png");

    // --- 2D: PurchaseService y TicketService ---
    var d4 = addDiagram(pkg, "05_CU_PurchaseAndTicketService", "Use Case",
        "UML 2.5: PurchaseService (:3004) y TicketService (:3005)");
    var b4 = addEl(pkg, "PurchaseService (:3004) & TicketService (:3005)", "Boundary");
    var aBuyer4 = addEl(pkg, "Comprador (BUYER)", "Actor");
    var aOrg4 = addEl(pkg, "Organizador (ORGANIZER)", "Actor");
    var aStaff4 = addEl(pkg, "Personal de Evento (STAFF)", "Actor");
    var aStripe4 = addEl(pkg, "Stripe Checkout API", "Actor", "Sistema externo");

    var cu08 = addEl(pkg, "CU-08 Procesar compra\n(Stripe Checkout Session)", "UseCase");
    var cu09 = addEl(pkg, "CU-09 Generar boleto digital\n(QR + MinIO tickets-qr)", "UseCase");
    var cu10 = addEl(pkg, "CU-10 Consultar mis boletos\ny descargar PDF / QR", "UseCase");
    var cu11 = addEl(pkg, "CU-11 Validar boleto QR", "UseCase");
    var cu13 = addEl(pkg, "CU-13 Consultar ventas\nde evento", "UseCase");

    place(d4, b4, 250, 30, 500, 520, 100);
    place(d4, aBuyer4, 65, 130, 50, 90, 1);
    place(d4, aStaff4, 65, 340, 50, 90, 1);
    place(d4, aOrg4, 65, 445, 50, 90, 1);
    place(d4, aStripe4, 845, 75, 50, 90, 1);

    place(d4, cu08, 370, 65, 260, 78, 1);
    place(d4, cu09, 370, 180, 260, 78, 1);
    place(d4, cu10, 370, 275, 260, 78, 1);
    place(d4, cu11, 370, 370, 260, 68, 1);
    place(d4, cu13, 370, 455, 260, 72, 1);

    connect(aBuyer4, cu08, "Association", "", "", "Unspecified");
    connect(aBuyer4, cu10, "Association", "", "", "Unspecified");
    connect(aStaff4, cu11, "Association", "", "", "Unspecified");
    connect(aOrg4, cu13, "Association", "", "", "Unspecified");
    connect(cu08, aStripe4, "Association", "", "", "Unspecified");
    connect(cu08, cu09, "Dependency", "", "include", "Source -> Destination");
    exportPng(d4, "05_CU_PurchaseAndTicketService.png");
}

/* =========================================================================
 * 3. VISTA LOGICA - DIAGRAMA UML DE CLASES (Seccion 3.1 - Estilo musa. p.28)
 * ========================================================================= */
function buildClassDiagram(rootPkg) {
    var pkg = addPkg(rootPkg, "03_Vista_Logica_Clases");
    var d = addDiagram(pkg, "06_Diagrama_Clases_Dominio", "Logical",
        "Vista L\u00f3gica UML 2.5 con tipos de dominio, visibilidad privada/p\u00fablica, composici\u00f3n y enumeraciones.");

    var eRol = addEl(pkg, "RolUsuario", "Class", "enumeration");
    addEnumLiteral(eRol, "BUYER", 0); addEnumLiteral(eRol, "ORGANIZER", 1); addEnumLiteral(eRol, "STAFF", 2); addEnumLiteral(eRol, "ADMIN", 3);

    var eEv = addEl(pkg, "EstadoEvento", "Class", "enumeration");
    addEnumLiteral(eEv, "DRAFT", 0); addEnumLiteral(eEv, "PUBLISHED", 1); addEnumLiteral(eEv, "CANCELLED", 2);

    var eEdad = addEl(pkg, "ClasificacionEdad", "Class", "enumeration");
    addEnumLiteral(eEdad, "ALL_AGES", 0); addEnumLiteral(eEdad, "AGE_13_PLUS", 1); addEnumLiteral(eEdad, "AGE_16_PLUS", 2); addEnumLiteral(eEdad, "AGE_18_PLUS", 3);

    var eTipoZ = addEl(pkg, "TipoZona", "Class", "enumeration");
    addEnumLiteral(eTipoZ, "NUMBERED", 0); addEnumLiteral(eTipoZ, "GENERAL", 1);

    var eAsiento = addEl(pkg, "EstadoAsiento", "Class", "enumeration");
    addEnumLiteral(eAsiento, "AVAILABLE", 0); addEnumLiteral(eAsiento, "RESERVED", 1); addEnumLiteral(eAsiento, "SOLD", 2);

    var eRes = addEl(pkg, "EstadoReserva", "Class", "enumeration");
    addEnumLiteral(eRes, "ACTIVE", 0); addEnumLiteral(eRes, "CONFIRMED", 1); addEnumLiteral(eRes, "CANCELLED", 2); addEnumLiteral(eRes, "EXPIRED", 3);

    var eComp = addEl(pkg, "EstadoCompra", "Class", "enumeration");
    addEnumLiteral(eComp, "CHECKOUT_PENDING", 0); addEnumLiteral(eComp, "PAID", 1); addEnumLiteral(eComp, "DECLINED", 2);

    var eBol = addEl(pkg, "EstadoBoleto", "Class", "enumeration");
    addEnumLiteral(eBol, "VALID", 0); addEnumLiteral(eBol, "USED", 1); addEnumLiteral(eBol, "CANCELLED", 2);

    var cUser = addEl(pkg, "Usuario", "Class");
    addAttr(cUser, "id", "long", 0);
    addAttr(cUser, "name", "String", 1);
    addAttr(cUser, "email", "String", 2);
    addAttr(cUser, "role", "RolUsuario", 3);
    addAttr(cUser, "status", "String", 4);
    addAttr(cUser, "phone", "String", 5);
    addAttr(cUser, "birthDate", "LocalDate", 6);
    addAttr(cUser, "acceptedTermsAt", "Instant", 7);
    addAttr(cUser, "organizationName", "String", 8);
    addAttr(cUser, "taxId", "String", 9);
    addAttr(cUser, "businessName", "String", 10);
    addAttr(cUser, "jobTitle", "String", 11);
    addAttr(cUser, "mustChangePassword", "boolean", 12);
    addOp(cUser, "validarPassword", "boolean", [{ name: "plain", type: "String" }], 0);
    addOp(cUser, "cambiarPassword", "void", [{ name: "newHash", type: "String" }], 1);

    var cToken = addEl(pkg, "TokenRefresco", "Class");
    addAttr(cToken, "id", "long", 0);
    addAttr(cToken, "tokenHash", "String", 1);
    addAttr(cToken, "expiresAt", "Instant", 2);
    addAttr(cToken, "revokedAt", "Instant", 3);
    addOp(cToken, "rotar", "TokenRefresco", [], 0);
    addOp(cToken, "revocar", "void", [], 1);

    var cRecinto = addEl(pkg, "Recinto", "Class");
    addAttr(cRecinto, "id", "long", 0);
    addAttr(cRecinto, "name", "String", 1);
    addAttr(cRecinto, "address", "String", 2);
    addAttr(cRecinto, "city", "String", 3);
    addAttr(cRecinto, "state", "String", 4);
    addAttr(cRecinto, "country", "String", 5);
    addAttr(cRecinto, "postalCode", "String", 6);
    addAttr(cRecinto, "maxCapacity", "Integer", 7);
    addAttr(cRecinto, "contactPhone", "String", 8);

    var cEvento = addEl(pkg, "Evento", "Class");
    addAttr(cEvento, "id", "long", 0);
    addAttr(cEvento, "title", "String", 1);
    addAttr(cEvento, "description", "String", 2);
    addAttr(cEvento, "category", "String", 3);
    addAttr(cEvento, "startsAt", "Instant", 4);
    addAttr(cEvento, "doorsOpenAt", "Instant", 5);
    addAttr(cEvento, "endsAt", "Instant", 6);
    addAttr(cEvento, "ageRestriction", "ClasificacionEdad", 7);
    addAttr(cEvento, "lineup", "String", 8);
    addAttr(cEvento, "posterKey", "String", 9);
    addAttr(cEvento, "status", "EstadoEvento", 10);
    addOp(cEvento, "publicar", "void", [], 0);
    addOp(cEvento, "cancelar", "void", [], 1);
    addOp(cEvento, "actualizarPoster", "void", [{ name: "key", type: "String" }], 2);

    var cAsig = addEl(pkg, "AsignacionPersonal", "Class");
    addAttr(cAsig, "assignedGate", "String", 0);
    addAttr(cAsig, "shiftNotes", "String", 1);
    addAttr(cAsig, "assignedAt", "Instant", 2);

    var cZona = addEl(pkg, "Zona", "Class");
    addAttr(cZona, "id", "long", 0);
    addAttr(cZona, "name", "String", 1);
    addAttr(cZona, "type", "TipoZona", 2);
    addAttr(cZona, "price", "BigDecimal", 3);
    addAttr(cZona, "capacity", "int", 4);
    addAttr(cZona, "reservedCount", "int", 5);
    addAttr(cZona, "soldCount", "int", 6);
    addOp(cZona, "descontarCupo", "boolean", [{ name: "qty", type: "int" }], 0);
    addOp(cZona, "liberarCupo", "void", [{ name: "qty", type: "int" }], 1);

    var cAsiento = addEl(pkg, "Asiento", "Class");
    addAttr(cAsiento, "id", "long", 0);
    addAttr(cAsiento, "rowLabel", "String", 1);
    addAttr(cAsiento, "seatNumber", "int", 2);
    addAttr(cAsiento, "status", "EstadoAsiento", 3);
    addOp(cAsiento, "bloquearParaReserva", "boolean", [], 0);
    addOp(cAsiento, "marcarVendido", "void", [], 1);
    addOp(cAsiento, "liberar", "void", [], 2);

    var cReserva = addEl(pkg, "Reserva", "Class");
    addAttr(cReserva, "id", "long", 0);
    addAttr(cReserva, "status", "EstadoReserva", 1);
    addAttr(cReserva, "total", "BigDecimal", 2);
    addAttr(cReserva, "currency", "String", 3);
    addAttr(cReserva, "expiresAt", "Instant", 4);
    addOp(cReserva, "calcularSegundosRestantes", "int", [], 0);
    addOp(cReserva, "confirmar", "void", [], 1);
    addOp(cReserva, "cancelar", "void", [], 2);

    var cItem = addEl(pkg, "ItemReserva", "Class");
    addAttr(cItem, "id", "long", 0);
    addAttr(cItem, "quantity", "int", 1);
    addAttr(cItem, "unitPrice", "BigDecimal", 2);

    var cCompra = addEl(pkg, "Compra", "Class");
    addAttr(cCompra, "id", "long", 0);
    addAttr(cCompra, "subtotal", "BigDecimal", 1);
    addAttr(cCompra, "serviceFee", "BigDecimal", 2);
    addAttr(cCompra, "taxAmount", "BigDecimal", 3);
    addAttr(cCompra, "total", "BigDecimal", 4);
    addAttr(cCompra, "currency", "String", 5);
    addAttr(cCompra, "checkoutSessionId", "String", 6);
    addAttr(cCompra, "paymentReference", "String", 7);
    addAttr(cCompra, "status", "EstadoCompra", 8);
    addAttr(cCompra, "failedAttempts", "int", 9);
    addAttr(cCompra, "ticketIssuance", "String", 10);
    addOp(cCompra, "marcarPagada", "void", [{ name: "ref", type: "String" }], 0);
    addOp(cCompra, "registrarIntentoFallido", "int", [], 1);

    var cIntento = addEl(pkg, "IntentoPago", "Class");
    addAttr(cIntento, "id", "long", 0);
    addAttr(cIntento, "attempt", "int", 1);
    addAttr(cIntento, "idempotencyKey", "String", 2);
    addAttr(cIntento, "amountCents", "int", 3);
    addAttr(cIntento, "status", "String", 4);

    var cBoleto = addEl(pkg, "BoletoDigital", "Class");
    addAttr(cBoleto, "id", "UUID", 0);
    addAttr(cBoleto, "signedToken", "String", 1);
    addAttr(cBoleto, "qrKey", "String", 2);
    addAttr(cBoleto, "accessGate", "String", 3);
    addAttr(cBoleto, "status", "EstadoBoleto", 4);
    addAttr(cBoleto, "usedAt", "Instant", 5);
    addOp(cBoleto, "validarAcceso", "boolean", [], 0);

    // Malla amplia con corredores libres de 100-140 px (sin cruzar ninguna clase)
    place(d, cUser, 80, 60, 240, 275, 1);
    place(d, cToken, 80, 420, 220, 145, 1);
    place(d, cAsig, 80, 635, 220, 115, 1);

    place(d, cRecinto, 420, 60, 220, 195, 1);
    place(d, cEvento, 420, 355, 240, 255, 1);

    place(d, cZona, 770, 355, 220, 200, 1);
    place(d, cAsiento, 770, 625, 220, 175, 1);

    place(d, cReserva, 770, 60, 220, 185, 1);
    place(d, cItem, 1100, 355, 200, 120, 1);

    place(d, cCompra, 1100, 60, 240, 240, 1);
    place(d, cIntento, 1430, 60, 210, 145, 1);
    place(d, cBoleto, 1430, 290, 220, 180, 1);

    // Enumeraciones ordenadas al margen inferior derecho (sin obstaculizar relaciones)
    place(d, eRol, 1100, 560, 145, 110, 1);
    place(d, eEv, 1265, 560, 145, 95, 1);
    place(d, eEdad, 1430, 560, 155, 110, 1);
    place(d, eTipoZ, 1605, 560, 145, 90, 1);
    place(d, eAsiento, 1100, 690, 145, 100, 1);
    place(d, eRes, 1265, 690, 145, 110, 1);
    place(d, eComp, 1430, 690, 165, 100, 1);
    place(d, eBol, 1615, 690, 145, 100, 1);

    // Relaciones ortogonales UML 2.5 con rutas dedicadas (Mode=3;TREE=OS;)
    var r1 = connect(cUser, cToken, "Association", "posee", "", "Source -> Destination", "1", "0..*", 2);
    routeLink(d, r1, "200:-375;", "Mode=3;TREE=OS;");

    var r2 = connect(cUser, cUser, "Association", "emplea", "", "Source -> Destination", "0..1", "0..*");
    routeLink(d, r2, "30:-115;30:-22;135:-22;", "Mode=3;TREE=OS;");

    var r3 = connect(cUser, cEvento, "Association", "organiza", "", "Source -> Destination", "1", "0..*");
    routeLink(d, r3, "370:-195;370:-440;", "Mode=3;TREE=OS;");

    var r4 = connect(cRecinto, cEvento, "Association", "aloja", "", "Source -> Destination", "1", "0..*");
    routeLink(d, r4, "530:-300;", "Mode=3;TREE=OS;");

    var r5 = connect(cEvento, cAsig, "Association", "asigna", "", "Source -> Destination", "1", "0..*", 2);
    routeLink(d, r5, "530:-695;", "Mode=3;TREE=OS;");

    var r6 = connect(cUser, cAsig, "Association", "cubre", "", "Source -> Destination", "1", "0..*");
    routeLink(d, r6, "20:-255;20:-690;", "Mode=3;TREE=OS;");

    var r7 = connect(cEvento, cZona, "Association", "define", "", "Source -> Destination", "1", "1..*", 2);
    routeLink(d, r7, "715:-455;", "Mode=3;TREE=OS;");

    var r8 = connect(cZona, cAsiento, "Association", "contiene", "", "Source -> Destination", "1", "0..*", 2);
    routeLink(d, r8, "880:-590;", "Mode=3;TREE=OS;");

    var r9 = connect(cUser, cReserva, "Association", "solicita", "", "Source -> Destination", "1", "0..*");
    routeLink(d, r9, "290:-25;815:-25;", "Mode=3;TREE=OS;");

    var r10 = connect(cReserva, cItem, "Association", "detalla", "", "Source -> Destination", "1", "1..*", 2);
    routeLink(d, r10, "1045:-180;1045:-400;", "Mode=3;TREE=OS;");

    var r11 = connect(cItem, cZona, "Association", "referencia", "", "Source -> Destination", "0..*", "1");
    routeLink(d, r11, "1045:-435;", "Mode=3;TREE=OS;");

    var r12 = connect(cItem, cAsiento, "Association", "bloquea", "", "Source -> Destination", "0..*", "0..1");
    routeLink(d, r12, "1045:-465;1045:-710;", "Mode=3;TREE=OS;");

    var r13 = connect(cReserva, cCompra, "Association", "liquida", "", "Source -> Destination", "1", "0..1");
    routeLink(d, r13, "1045:-135;", "Mode=3;TREE=OS;");

    var r14 = connect(cCompra, cIntento, "Association", "registra", "", "Source -> Destination", "1", "0..*", 2);
    routeLink(d, r14, "1385:-135;", "Mode=3;TREE=OS;");

    var r15 = connect(cCompra, cBoleto, "Association", "emite", "", "Source -> Destination", "1", "1..*", 2);
    routeLink(d, r15, "1385:-220;1385:-360;", "Mode=3;TREE=OS;");

    exportPng(d, "06_Diagrama_Clases_Dominio.png");
}

/* =========================================================================
 * 4. VISTA DE IMPLEMENTACION - DIAGRAMA DE COMPONENTES (Estilo musa. p.29)
 *    Disposicion por capas arriba -> abajo con enlaces ortogonales sin cruces
 * ========================================================================= */
function buildComponentDiagram(rootPkg) {
    var pkg = addPkg(rootPkg, "04_Vista_Implementacion");
    var d = addDiagram(pkg, "07_Diagrama_Componentes", "Component",
        "Vista de Implementaci\u00f3n UML 2.5 en capas (Clientes -> API Gateway -> Microservicios -> BDs / Externos).");

    var cMob = addEl(pkg, "App M\u00f3vil Android\n(Kotlin / BUYER - STAFF)", "Component");
    var cDesk = addEl(pkg, "App Escritorio\n(JavaFX 21 / BUYER - ORGANIZER - ADMIN)", "Component");
    var cPost = addEl(pkg, "Postman / Newman\n(Pruebas E2E)", "Component");

    var cGw = addEl(pkg, "API Gateway (:8080)\nExpress / JWT HS256 / 100 KB / Timeouts", "Component");
    var cId = addEl(pkg, "IdentityService\n(:3001)", "Component");
    var cCat = addEl(pkg, "CatalogService\n(:3002)", "Component");
    var cInv = addEl(pkg, "InventoryService\n(:3003)", "Component");
    var cPur = addEl(pkg, "PurchaseService\n(:3004)", "Component");
    var cTkt = addEl(pkg, "TicketService\n(:3005)", "Component");

    var dbId = addEl(pkg, "tickethub_identity", "Component", "database");
    var dbCat = addEl(pkg, "tickethub_catalog", "Component", "database");
    var dbInv = addEl(pkg, "tickethub_inventory", "Component", "database");
    var dbPur = addEl(pkg, "tickethub_purchase", "Component", "database");
    var dbTkt = addEl(pkg, "tickethub_ticket", "Component", "database");

    var cMail = addEl(pkg, "Mailpit SMTP\n(:1025 / :8025)", "Component", "external");
    var cMinio = addEl(pkg, "MinIO Object Storage\n(posters, tickets-qr)", "Component", "storage");
    var cStripe = addEl(pkg, "Stripe Checkout API\n(checkout.stripe.com)", "Component", "external");

    // Capa 1 (Arriba): Clientes
    place(d, cMob, 240, 35, 220, 68, 1);
    place(d, cDesk, 595, 35, 260, 68, 1);
    place(d, cPost, 975, 35, 200, 68, 1);

    // Capa 2: API Gateway
    place(d, cGw, 585, 165, 280, 76, 1);

    // Capa 3: 5 Microservicios en fila horizontal con corredores de 105 px
    place(d, cId, 50, 315, 185, 68, 1);
    place(d, cCat, 340, 315, 185, 68, 1);
    place(d, cInv, 630, 315, 185, 68, 1);
    place(d, cPur, 920, 315, 185, 68, 1);
    place(d, cTkt, 1210, 315, 185, 68, 1);

    // Capa 4: 5 Bases de datos aisladas directamente debajo de cada microservicio
    place(d, dbId, 57, 535, 170, 52, 1);
    place(d, dbCat, 347, 535, 170, 52, 1);
    place(d, dbInv, 637, 535, 170, 52, 1);
    place(d, dbPur, 927, 535, 170, 52, 1);
    place(d, dbTkt, 1217, 535, 170, 52, 1);

    // Capa 5 (Abajo): Servicios externos y almacenamiento bien separados
    place(d, cMail, 50, 675, 185, 62, 1);
    place(d, cMinio, 610, 675, 225, 66, 1);
    place(d, cStripe, 1085, 675, 215, 62, 1);

    // Interfaces UML 2.5 (Lollipop / Socket) sin cruzarse con textos
    addPortInterface(cGw, "REST /api/v1", "ProvidedInterface", d, 569, 195);
    addPortInterface(cId, "REST /auth,/users", "ProvidedInterface", d, 134, 299);
    addPortInterface(cCat, "REST /events,/venues", "ProvidedInterface", d, 424, 299);
    addPortInterface(cInv, "REST /zones,/reservations", "ProvidedInterface", d, 714, 299);
    addPortInterface(cPur, "REST /purchases", "ProvidedInterface", d, 1004, 299);
    addPortInterface(cTkt, "REST /tickets", "ProvidedInterface", d, 1294, 299);
    addPortInterface(cPur, "Checkout API", "RequiredInterface", d, 1085, 383);

    // Clientes -> Gateway
    routeLink(d, connect(cMob, cGw, "Dependency", "HTTP :8080/api/v1", "use", "Source -> Destination"), "350:-135;645:-135;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cDesk, cGw, "Dependency", "HTTP :8080/api/v1", "use", "Source -> Destination"), "725:-135;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cPost, cGw, "Dependency", "HTTP :8080/api/v1", "use", "Source -> Destination"), "1075:-135;805:-135;", "Mode=3;TREE=OS;");

    // Gateway -> Microservicios (carril de distribucion y=272)
    routeLink(d, connect(cGw, cId, "Dependency", "HTTP :3001", "REST", "Source -> Destination"), "620:-272;142:-272;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cGw, cCat, "Dependency", "HTTP :3002", "REST", "Source -> Destination"), "670:-272;432:-272;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cGw, cInv, "Dependency", "HTTP :3003", "REST", "Source -> Destination"), "722:-272;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cGw, cPur, "Dependency", "HTTP :3004", "REST", "Source -> Destination"), "775:-272;1012:-272;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cGw, cTkt, "Dependency", "HTTP :3005", "REST", "Source -> Destination"), "825:-272;1302:-272;", "Mode=3;TREE=OS;");

    // Comunicacion interna X-Internal-Token en carriles dedicados sin empalmes
    routeLink(d, connect(cCat, cInv, "Dependency", "/internal/zones", "X-Internal-Token", "Source -> Destination"), "578:-335;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cInv, cCat, "Dependency", "/internal/events", "X-Internal-Token", "Source -> Destination"), "578:-366;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cPur, cInv, "Dependency", "/internal/confirm-sale", "X-Internal-Token", "Source -> Destination"), "868:-349;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cPur, cTkt, "Dependency", "/internal/tickets/issue", "X-Internal-Token", "Source -> Destination"), "1158:-349;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cTkt, cCat, "Dependency", "/internal/events", "X-Internal-Token", "Source -> Destination"), "1335:-442;460:-442;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cTkt, cInv, "Dependency", "/internal/zones", "X-Internal-Token", "Source -> Destination"), "1265:-470;750:-470;", "Mode=3;TREE=OS;");

    // Persistencia vertical directa a cada MySQL
    routeLink(d, connect(cId, dbId, "Dependency", "SQL :3306", "MySQL", "Source -> Destination"), "142:-510;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cCat, dbCat, "Dependency", "SQL :3306", "MySQL", "Source -> Destination"), "432:-510;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cInv, dbInv, "Dependency", "SQL :3306", "MySQL", "Source -> Destination"), "722:-510;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cPur, dbPur, "Dependency", "SQL :3306", "MySQL", "Source -> Destination"), "1012:-510;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cTkt, dbTkt, "Dependency", "SQL :3306", "MySQL", "Source -> Destination"), "1302:-510;", "Mode=3;TREE=OS;");

    // Externos bordeando limpiamente las BDs sin cruzarse
    routeLink(d, connect(cId, cMail, "Dependency", "SMTP :1025", "SMTP", "Source -> Destination"), "25:-350;25:-705;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cCat, cMinio, "Dependency", "S3 API :9000 (posters)", "S3", "Source -> Destination"), "315:-350;315:-635;665:-635;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cTkt, cMinio, "Dependency", "S3 API :9000 (tickets-qr)", "S3", "Source -> Destination"), "1430:-350;1430:-628;785:-628;", "Mode=3;TREE=OS;");
    routeLink(d, connect(cPur, cStripe, "Dependency", "HTTPS Checkout Sessions", "HTTPS", "Source -> Destination"), "1145:-380;1145:-645;", "Mode=3;TREE=OS;");

    exportPng(d, "07_Diagrama_Componentes.png");
}

/* =========================================================================
 * 5. VISTA DE PROCESOS - 5 DIAGRAMAS DE SECUENCIA (Estilo musa. pags. 30-44)
 * ========================================================================= */
function buildSequenceDiagrams(rootPkg) {
    var pkg = addPkg(rootPkg, "05_Vista_Procesos_Secuencia");

    // --- 5.1 CU-02 Iniciar Sesion ---
    var d1 = addDiagram(pkg, "08_Seq_CU02_IniciarSesion", "Sequence", "Secuencia UML 2.5: CU-02 Iniciar Sesi\u00f3n");
    var u1 = addEl(pkg, "usuario : Actor", "Actor");
    var cli1 = addEl(pkg, "cliente : ClienteApp", "Sequence");
    var gw1 = addEl(pkg, "gw : APIGateway", "Sequence");
    var id1 = addEl(pkg, "identity : IdentityService", "Sequence");
    var db1 = addEl(pkg, "db : tickethub_identity", "Sequence");

    place(d1, u1, 45, 30, 50, 60, 1);
    place(d1, cli1, 290, 30, 130, 50, 1);
    place(d1, gw1, 490, 30, 130, 50, 1);
    place(d1, id1, 695, 30, 150, 50, 1);
    place(d1, db1, 915, 30, 150, 50, 1);

    seqMsg(1, u1, cli1, "ingresarCredenciales(email, password)", false);
    seqMsg(2, cli1, gw1, "POST /api/v1/auth/login(email, password)", false);
    seqMsg(3, gw1, gw1, "validarPayloadMax100KB()", false);
    seqMsg(4, gw1, id1, "POST /auth/login(email, password)", false);
    seqMsg(5, id1, db1, "buscarUsuarioPorEmail(email)", false);
    seqMsg(6, db1, id1, "registroUsuario(passwordHash, role, status)", true);
    seqMsg(7, id1, gw1, "401 INVALID_CREDENTIALS()", true);
    seqMsg(8, id1, gw1, "403 ACCOUNT_SUSPENDED()", true);
    seqMsg(9, id1, db1, "guardarRefreshToken(userId, tokenHashSha256)", false);
    seqMsg(10, db1, id1, "tokenPersistido()", true);
    seqMsg(11, id1, gw1, "200 OK(accessToken, refreshToken, user)", true);
    seqMsg(12, gw1, cli1, "200 OK(tokens, user)", true);
    seqMsg(13, cli1, cli1, "validarRolEnPlataformaYGuardarTokens()", false);
    seqMsg(14, cli1, u1, "mostrarPanelPrincipal()", true);

    // Fragmento inicia en x=110 para dejar pasillo limpio a las guardas sin cruzar Actor
    addFragment(pkg, d1, 0, 110, 315, 975, 330, [
        { guard: "password invalido", size: 52 },
        { guard: "status != ACTIVE", size: 52 },
        { guard: "credenciales v\u00e1lidas y status == ACTIVE", size: 226 }
    ]);
    exportPng(d1, "08_Seq_CU02_IniciarSesion.png");

    // --- 5.2 CU-06 Reservar Asiento ---
    var d2 = addDiagram(pkg, "09_Seq_CU06_ReservarAsiento", "Sequence", "Secuencia UML 2.5: CU-06 Reservar Asiento (ACID)");
    var u2 = addEl(pkg, "comprador : BUYER", "Actor");
    var cli2 = addEl(pkg, "app : ClienteApp", "Sequence");
    var gw2 = addEl(pkg, "gw : APIGateway", "Sequence");
    var inv2 = addEl(pkg, "inv : InventoryService", "Sequence");
    var cat2 = addEl(pkg, "cat : CatalogService", "Sequence");
    var db2 = addEl(pkg, "db : tickethub_inventory", "Sequence");

    place(d2, u2, 40, 30, 50, 60, 1);
    place(d2, cli2, 290, 30, 125, 50, 1);
    place(d2, gw2, 475, 30, 125, 50, 1);
    place(d2, inv2, 660, 30, 140, 50, 1);
    place(d2, cat2, 860, 30, 140, 50, 1);
    place(d2, db2, 1060, 30, 155, 50, 1);

    seqMsg(1, u2, cli2, "seleccionarAsientosYPulsarReservar()", false);
    seqMsg(2, cli2, gw2, "POST /api/v1/reservations(eventId, items, bearerJwt)", false);
    seqMsg(3, gw2, gw2, "verificarJwtHS256()", false);
    seqMsg(4, gw2, inv2, "POST /reservations(eventId, items)", false);
    seqMsg(5, inv2, cat2, "GET /internal/events(eventId, internalToken)", false);
    seqMsg(6, cat2, inv2, "eventoPublicado(PUBLISHED)", true);
    seqMsg(7, inv2, db2, "bloquearFilasEnTransaccion(SELECT ... FOR UPDATE)", false);
    seqMsg(8, db2, inv2, "estadoAsientosYReservaActiva()", true);
    seqMsg(9, inv2, gw2, "409 ACTIVE_RESERVATION_EXISTS / SEAT_UNAVAILABLE()", true);
    seqMsg(10, inv2, db2, "reservarAsientosYCrearReserva(TTL 600s, COMMIT)", false);
    seqMsg(11, db2, inv2, "reservationCreated(reservationId)", true);
    seqMsg(12, inv2, gw2, "201 Created(id, status ACTIVE, secondsRemaining 600)", true);
    seqMsg(13, gw2, cli2, "201 Created(reserva)", true);
    seqMsg(14, cli2, u2, "mostrarResumenYRedirigirACheckout()", true);

    addFragment(pkg, d2, 0, 110, 375, 1125, 275, [
        { guard: "reserva activa o asiento ocupado", size: 55 },
        { guard: "sin conflicto y asientos disponibles", size: 220 }
    ]);
    exportPng(d2, "09_Seq_CU06_ReservarAsiento.png");

    // --- 5.3 CU-08 Procesar Compra (Stripe Checkout Session + TicketService) ---
    var d3 = addDiagram(pkg, "10_Seq_CU08_ProcesarCompra", "Sequence",
        "Secuencia UML 2.5: CU-08 Procesar Compra via Stripe Checkout Session en Servidor + TicketService.");
    var u3 = addEl(pkg, "comprador : BUYER", "Actor");
    var cli3 = addEl(pkg, "app : ClienteApp", "Sequence");
    var gw3 = addEl(pkg, "gw : APIGateway", "Sequence");
    var pur3 = addEl(pkg, "pur : PurchaseService", "Sequence");
    var inv3 = addEl(pkg, "inv : InventoryService", "Sequence");
    var str3 = addEl(pkg, "stripe : StripeCheckoutAPI", "Sequence");
    var tkt3 = addEl(pkg, "tkt : TicketService", "Sequence");
    var db3 = addEl(pkg, "db : tickethub_purchase", "Sequence");

    place(d3, u3, 30, 30, 45, 60, 1);
    place(d3, cli3, 285, 30, 115, 50, 1);
    place(d3, gw3, 450, 30, 115, 50, 1);
    place(d3, pur3, 615, 30, 135, 50, 1);
    place(d3, inv3, 800, 30, 130, 50, 1);
    place(d3, str3, 980, 30, 140, 50, 1);
    place(d3, tkt3, 1170, 30, 125, 50, 1);
    place(d3, db3, 1345, 30, 145, 50, 1);

    seqMsg(1, u3, cli3, "confirmarCheckout()", false);
    seqMsg(2, cli3, gw3, "POST /api/v1/purchases/checkout-session(reservationId)", false);
    seqMsg(3, gw3, pur3, "POST /purchases/checkout-session(reservationId)", false);
    seqMsg(4, pur3, inv3, "GET /internal/reservations(id, internalToken)", false);
    seqMsg(5, inv3, pur3, "200 OK(ACTIVE, total, items)", true);
    seqMsg(6, pur3, str3, "POST /v1/checkout/sessions(STRIPE_SECRET_KEY)", false);
    seqMsg(7, str3, pur3, "200 OK(cs_test, checkoutUrl)", true);
    seqMsg(8, pur3, db3, "insertPurchase(CHECKOUT_PENDING, subtotal, serviceFee, tax)", false);
    seqMsg(9, pur3, cli3, "201 Created(purchaseId, checkoutSessionId, checkoutUrl)", true);
    seqMsg(10, cli3, str3, "abrirNavegadorYCompletarPago(checkoutUrl)", false);
    seqMsg(11, cli3, gw3, "POST /api/v1/purchases/checkout-session/verify(sessionId)", false);
    seqMsg(12, gw3, pur3, "POST /purchases/checkout-session/verify(sessionId)", false);
    seqMsg(13, pur3, str3, "GET /v1/checkout/sessions(sessionId)", false);
    seqMsg(14, str3, pur3, "200 OK(complete, payment_status paid)", true);
    seqMsg(15, pur3, inv3, "POST /internal/reservations/confirm-sale(id)", false);
    seqMsg(16, inv3, pur3, "200 OK(asientos SOLD, reserva CONFIRMED)", true);
    seqMsg(17, pur3, tkt3, "POST /internal/tickets/issue(purchaseId, items)", false);
    seqMsg(18, tkt3, pur3, "201 Created(ticketIds, qrKeys MinIO tickets-qr)", true);
    seqMsg(19, pur3, db3, "updatePurchasePaidAndIssued(purchaseId, ticketIds)", false);
    seqMsg(20, pur3, cli3, "200 OK(PAID, ISSUED, ticketIds)", true);
    seqMsg(21, cli3, u3, "mostrarBoletosYDescargarPDF()", true);

    addFragment(pkg, d3, 4, 105, 445, 1400, 390, [
        { guard: "polling verificaci\u00f3n hasta paid", size: 390 }
    ]);
    exportPng(d3, "10_Seq_CU08_ProcesarCompra.png");

    // --- 5.4 CU-11 Validar Boleto Digital ---
    var d4 = addDiagram(pkg, "11_Seq_CU11_ValidarBoleto", "Sequence", "Secuencia UML 2.5: CU-11 Validar Boleto Digital");
    var u4 = addEl(pkg, "staff : STAFF", "Actor");
    var cli4 = addEl(pkg, "movil : AppM\u00f3vil", "Sequence");
    var gw4 = addEl(pkg, "gw : APIGateway", "Sequence");
    var tkt4 = addEl(pkg, "tkt : TicketService", "Sequence");
    var db4 = addEl(pkg, "db : tickethub_ticket", "Sequence");

    place(d4, u4, 45, 30, 50, 60, 1);
    place(d4, cli4, 290, 30, 125, 50, 1);
    place(d4, gw4, 480, 30, 125, 50, 1);
    place(d4, tkt4, 670, 30, 145, 50, 1);
    place(d4, db4, 890, 30, 155, 50, 1);

    seqMsg(1, u4, cli4, "escanearCodigoQR()", false);
    seqMsg(2, cli4, gw4, "POST /api/v1/tickets/validate(signedToken, bearerStaff)", false);
    seqMsg(3, gw4, tkt4, "POST /tickets/validate(signedToken)", false);
    seqMsg(4, tkt4, tkt4, "verificarFirmaJWS(TICKET_SIGNING_SECRET)", false);
    seqMsg(5, tkt4, gw4, "422 INVALID_SIGNATURE()", true);
    seqMsg(6, tkt4, db4, "buscarBoletoParaActualizar(ticketId, FOR UPDATE)", false);
    seqMsg(7, db4, tkt4, "boleto(status, used_at)", true);
    seqMsg(8, tkt4, gw4, "409 TICKET_ALREADY_USED()", true);
    seqMsg(9, tkt4, db4, "marcarBoletoUsado(ticketId, NOW, validatedBy)", false);
    seqMsg(10, db4, tkt4, "boletoActualizado()", true);
    seqMsg(11, tkt4, cli4, "200 OK(ACCESS_GRANTED, zone, seat, accessGate)", true);
    seqMsg(12, cli4, u4, "mostrarAccesoPermitido()", true);

    addFragment(pkg, d4, 0, 110, 276, 955, 324, [
        { guard: "firma JWS inv\u00e1lida", size: 54 },
        { guard: "status == USED o CANCELLED", size: 95 },
        { guard: "firma v\u00e1lida y status == VALID", size: 175 }
    ]);
    exportPng(d4, "11_Seq_CU11_ValidarBoleto.png");

    // --- 5.5 CU-15 Registrar Organizador ---
    var d5 = addDiagram(pkg, "12_Seq_CU15_RegistrarOrganizador", "Sequence", "Secuencia UML 2.5: CU-15 Registrar Organizador");
    var u5 = addEl(pkg, "admin : ADMIN", "Actor");
    var cli5 = addEl(pkg, "desk : AppEscritorio", "Sequence");
    var gw5 = addEl(pkg, "gw : APIGateway", "Sequence");
    var id5 = addEl(pkg, "id : IdentityService", "Sequence");
    var db5 = addEl(pkg, "db : tickethub_identity", "Sequence");
    var smtp5 = addEl(pkg, "mail : MailpitSMTP", "Sequence");

    place(d5, u5, 40, 30, 50, 60, 1);
    place(d5, cli5, 290, 30, 130, 50, 1);
    place(d5, gw5, 480, 30, 125, 50, 1);
    place(d5, id5, 665, 30, 145, 50, 1);
    place(d5, db5, 870, 30, 150, 50, 1);
    place(d5, smtp5, 1080, 30, 135, 50, 1);

    seqMsg(1, u5, cli5, "llenarFormularioOrganizador(datosFiscalesYContacto)", false);
    seqMsg(2, cli5, gw5, "POST /api/v1/admin/organizers(name, email, orgName, taxId)", false);
    seqMsg(3, gw5, id5, "POST /admin/organizers(datosOrganizador, rol ADMIN)", false);
    seqMsg(4, id5, db5, "verificarEmailUnico(email)", false);
    seqMsg(5, db5, id5, "resultadoDisponibilidad(disponible)", true);
    seqMsg(6, id5, id5, "generarPasswordTemporalYHashBcrypt()", false);
    seqMsg(7, id5, db5, "insertOrganizer(ORGANIZER, must_change_password true)", false);
    seqMsg(8, db5, id5, "organizadorCreado(organizerId)", true);
    seqMsg(9, id5, smtp5, "enviarCorreoCredencialesTemporales(email, tempPassword)", false);
    seqMsg(10, smtp5, id5, "250 OK(encolado en Mailpit)", true);
    seqMsg(11, id5, cli5, "201 Created(user, credentialsEmailSent true)", true);
    seqMsg(12, cli5, u5, "confirmarAltaYEnvio()", true);

    addFragment(pkg, d5, 1, 110, 295, 1125, 285, [
        { guard: "email no registrado", size: 285 }
    ]);
    exportPng(d5, "12_Seq_CU15_RegistrarOrganizador.png");
}

/* =========================================================================
 * 6. VISTA DE DESPLIEGUE EN AZURE + CI/CD (Seccion 3.1 - Estilo musa. p.45)
 * ========================================================================= */
function buildDeploymentDiagram(rootPkg) {
    var pkg = addPkg(rootPkg, "06_Vista_Despliegue");
    var d = addDiagram(pkg, "13_Diagrama_Despliegue_Azure", "Deployment",
        "Vista de Despliegue UML 2.5 en Azure VM (172.178.124.159) con CI/CD GitHub Actions.");

    var nDesk = addEl(pkg, "Estaci\u00f3n de Trabajo Cliente", "Node", "device");
    var eeJvm = addEl(pkg, "JVM 17 + JavaFX 21", "Node", "executionEnvironment");
    var artDesk = addEl(pkg, "TicketHubClient.jar", "Artifact");

    var nMob = addEl(pkg, "Dispositivo M\u00f3vil Android", "Node", "device");
    var eeAnd = addEl(pkg, "Android Runtime (API 26+)", "Node", "executionEnvironment");
    var artMob = addEl(pkg, "TicketHub.apk", "Artifact");

    var nGh = addEl(pkg, "GitHub Actions Runner", "Node", "device");
    var artCd = addEl(pkg, ".github/workflows/test.yml\n(CI Lint / Tests + CD SSH)", "Artifact");

    var nAzure = addEl(pkg, "VM Linux Azure (IP P\u00fablica: 172.178.124.159)", "Node", "device");
    var eeDocker = addEl(pkg, "Docker Engine + Docker Compose (Red privada: tickethub)", "Node", "executionEnvironment");

    var aGw = addEl(pkg, "gateway (:8080 expuesto)", "Artifact", "container");
    var aId = addEl(pkg, "identity-service (:3001)", "Artifact", "container");
    var aCat = addEl(pkg, "catalog-service (:3002)", "Artifact", "container");
    var aInv = addEl(pkg, "inventory-service (:3003)", "Artifact", "container");
    var aPur = addEl(pkg, "purchase-service (:3004)", "Artifact", "container");
    var aTkt = addEl(pkg, "ticket-service (:3005)", "Artifact", "container");
    var aMy = addEl(pkg, "mysql 8.4 (:3306 interno)\n5 esquemas aislados", "Artifact", "database");
    var aMinio = addEl(pkg, "minio (:9000 / :9001)\nposters + tickets-qr", "Artifact", "storage");
    var aMail = addEl(pkg, "mailpit (:1025 / :8025)\nSMTP interno", "Artifact", "container");

    var nStripe = addEl(pkg, "Nube Stripe (Modo Prueba)", "Node", "device");
    var aStripe = addEl(pkg, "api.stripe.com /\ncheckout.stripe.com", "Artifact");

    // Carril superior despejado para Estacion <-> Stripe sin cruzar VM Linux Azure
    place(d, nDesk, 35, 30, 260, 155, 90);
    place(d, eeJvm, 52, 72, 226, 98, 50);
    place(d, artDesk, 70, 114, 190, 44, 1);

    place(d, nStripe, 910, 30, 250, 155, 90);
    place(d, aStripe, 932, 85, 206, 68, 1);

    // Columna izquierda inferior: Android y CI/CD Runner
    place(d, nMob, 35, 225, 260, 155, 90);
    place(d, eeAnd, 52, 267, 226, 98, 50);
    place(d, artMob, 70, 309, 190, 44, 1);

    place(d, nGh, 35, 420, 260, 125, 90);
    place(d, artCd, 52, 466, 226, 60, 1);

    // VM Linux Azure desplazada abajo/derecha para corredor limpio superior
    place(d, nAzure, 395, 215, 765, 420, 90);
    place(d, eeDocker, 415, 260, 725, 358, 50);

    place(d, aGw, 440, 315, 205, 55, 1);
    place(d, aId, 685, 310, 205, 44, 1);
    place(d, aCat, 685, 366, 205, 44, 1);
    place(d, aInv, 685, 422, 205, 44, 1);
    place(d, aPur, 910, 310, 205, 44, 1);
    place(d, aTkt, 910, 366, 205, 44, 1);

    place(d, aMy, 440, 525, 215, 68, 1);
    place(d, aMinio, 685, 525, 205, 68, 1);
    place(d, aMail, 910, 525, 205, 68, 1);

    var l1 = connect(nDesk, nStripe, "CommunicationPath", "HTTPS :443 checkout.stripe.com", "HTTPS", "Unspecified");
    routeLink(d, l1, "600:-105;", "Mode=3;TREE=OS;");

    var l2 = connect(nDesk, nAzure, "CommunicationPath", "HTTP :8080/api/v1", "HTTP", "Unspecified");
    routeLink(d, l2, "345:-155;345:-260;", "Mode=3;TREE=OS;");

    var l3 = connect(nMob, nAzure, "CommunicationPath", "HTTP/HTTPS :8080/api/v1", "HTTP", "Unspecified");
    routeLink(d, l3, "345:-305;", "Mode=3;TREE=OS;");

    var l4 = connect(nGh, nAzure, "CommunicationPath", "SSH :22 (deploy-azure.sh)", "SSH", "Source -> Destination");
    routeLink(d, l4, "345:-482;", "Mode=3;TREE=OS;");

    var l5 = connect(nAzure, nStripe, "CommunicationPath", "HTTPS :443 Checkout API", "HTTPS", "Unspecified");
    routeLink(d, l5, "1035:-200;", "Mode=3;TREE=OS;");

    exportPng(d, "13_Diagrama_Despliegue_Azure.png");
}

/* =========================================================================
 * 7. MODELO DE DATOS - DIAGRAMAS ENTIDAD-RELACION (MySQL 8.4 - Seccion 3.2)
 * ========================================================================= */
function buildDataModelDiagrams(rootPkg) {
    var pkg = addPkg(rootPkg, "07_Modelo_Datos_ER");

    // --- 7.1 tickethub_identity ---
    var tUsers = addTable(pkg, "identity_users", "Esquema tickethub_identity");
    addCol(tUsers, "id", "BIGINT UNSIGNED", true, true);
    addCol(tUsers, "name", "VARCHAR(120)", true, false);
    addCol(tUsers, "email", "VARCHAR(255)", true, false);
    addCol(tUsers, "password_hash", "CHAR(60)", true, false);
    addCol(tUsers, "role", "ENUM('BUYER','STAFF','ORGANIZER','ADMIN')", true, false);
    addCol(tUsers, "status", "ENUM('ACTIVE','SUSPENDED')", true, false);
    addCol(tUsers, "organization_name", "VARCHAR(160)", false, false);
    addCol(tUsers, "employer_id", "BIGINT UNSIGNED", false, false);
    addCol(tUsers, "phone", "VARCHAR(20)", false, false);
    addCol(tUsers, "birth_date", "DATE", false, false);
    addCol(tUsers, "accepted_terms_at", "DATETIME", false, false);
    addCol(tUsers, "tax_id", "VARCHAR(20)", false, false);
    addCol(tUsers, "business_name", "VARCHAR(200)", false, false);
    addCol(tUsers, "business_address", "VARCHAR(255)", false, false);
    addCol(tUsers, "business_city", "VARCHAR(120)", false, false);
    addCol(tUsers, "website_url", "VARCHAR(255)", false, false);
    addCol(tUsers, "organizer_description", "VARCHAR(500)", false, false);
    addCol(tUsers, "job_title", "VARCHAR(80)", false, false);
    addCol(tUsers, "must_change_password", "BOOLEAN", true, false);
    addCol(tUsers, "deleted_at", "DATETIME", false, false);
    addConstraint(tUsers, "PK_users", "PK", ["id"]);
    addConstraint(tUsers, "uq_users_email", "unique", ["email"]);

    var tTokens = addTable(pkg, "identity_refresh_tokens", "Esquema tickethub_identity");
    addCol(tTokens, "id", "BIGINT UNSIGNED", true, true);
    addCol(tTokens, "user_id", "BIGINT UNSIGNED", true, false);
    addCol(tTokens, "token_hash", "CHAR(64)", true, false);
    addCol(tTokens, "expires_at", "DATETIME", true, false);
    addCol(tTokens, "revoked_at", "DATETIME", false, false);
    addCol(tTokens, "created_at", "DATETIME", true, false);
    addConstraint(tTokens, "PK_refresh_tokens", "PK", ["id"]);
    addConstraint(tTokens, "uq_refresh_tokens_hash", "unique", ["token_hash"]);
    var fkUserEmp = addFk(tUsers, tUsers, "fk_users_employer", "employer_id", "0..*", "0..1");
    var fkTokUser = addFk(tTokens, tUsers, "fk_refresh_tokens_user", "user_id", "0..*", "1");

    var dId = addDiagram(pkg, "14_ER_Identity", "Logical", "Modelo ER: tickethub_identity");
    place(dId, tUsers, 90, 50, 315, tableHeight(tUsers), 1);
    place(dId, tTokens, 540, 140, 275, tableHeight(tTokens), 1);
    routeLink(dId, fkUserEmp, "40:-200;40:-22;195:-22;", "Mode=3;TREE=OS;");
    routeLink(dId, fkTokUser, "475:-225;", "Mode=3;TREE=OS;");
    exportPng(dId, "14_ER_Identity.png");

    // --- 7.2 tickethub_catalog ---
    var tVenues = addTable(pkg, "catalog_venues", "Esquema tickethub_catalog");
    addCol(tVenues, "id", "BIGINT UNSIGNED", true, true);
    addCol(tVenues, "name", "VARCHAR(160)", true, false);
    addCol(tVenues, "address", "VARCHAR(255)", true, false);
    addCol(tVenues, "city", "VARCHAR(120)", true, false);
    addCol(tVenues, "state", "VARCHAR(120)", false, false);
    addCol(tVenues, "country", "VARCHAR(80)", false, false);
    addCol(tVenues, "postal_code", "VARCHAR(15)", false, false);
    addCol(tVenues, "max_capacity", "INT UNSIGNED", false, false);
    addCol(tVenues, "contact_phone", "VARCHAR(20)", false, false);
    addCol(tVenues, "access_notes", "VARCHAR(500)", false, false);
    addConstraint(tVenues, "PK_venues", "PK", ["id"]);

    var tEvents = addTable(pkg, "catalog_events", "Esquema tickethub_catalog");
    addCol(tEvents, "id", "BIGINT UNSIGNED", true, true);
    addCol(tEvents, "organizer_id", "BIGINT UNSIGNED", true, false);
    addCol(tEvents, "venue_id", "BIGINT UNSIGNED", true, false);
    addCol(tEvents, "title", "VARCHAR(160)", true, false);
    addCol(tEvents, "description", "TEXT", true, false);
    addCol(tEvents, "category", "ENUM('CONCERT','RECITAL','FESTIVAL','THEATER','SPORTS','OTHER')", true, false);
    addCol(tEvents, "starts_at", "DATETIME", true, false);
    addCol(tEvents, "doors_open_at", "DATETIME", false, false);
    addCol(tEvents, "ends_at", "DATETIME", false, false);
    addCol(tEvents, "age_restriction", "ENUM('ALL_AGES','AGE_13_PLUS','AGE_16_PLUS','AGE_18_PLUS')", true, false);
    addCol(tEvents, "lineup", "VARCHAR(500)", false, false);
    addCol(tEvents, "access_policy", "VARCHAR(1000)", false, false);
    addCol(tEvents, "poster_key", "VARCHAR(255)", false, false);
    addCol(tEvents, "status", "ENUM('DRAFT','PUBLISHED','CANCELLED')", true, false);
    addConstraint(tEvents, "PK_events", "PK", ["id"]);
    var fkEvVen = addFk(tEvents, tVenues, "fk_events_venue", "venue_id", "0..*", "1");

    var tEvStaff = addTable(pkg, "catalog_event_staff", "Esquema tickethub_catalog");
    addCol(tEvStaff, "event_id", "BIGINT UNSIGNED", true, true);
    addCol(tEvStaff, "user_id", "BIGINT UNSIGNED", true, true);
    addCol(tEvStaff, "assigned_gate", "VARCHAR(80)", false, false);
    addCol(tEvStaff, "shift_notes", "VARCHAR(255)", false, false);
    addCol(tEvStaff, "assigned_at", "DATETIME", true, false);
    addConstraint(tEvStaff, "PK_event_staff", "PK", ["event_id", "user_id"]);
    var fkStEv = addFk(tEvStaff, tEvents, "fk_event_staff_event", "event_id", "0..*", "1");

    var dCat = addDiagram(pkg, "15_ER_Catalog", "Logical", "Modelo ER: tickethub_catalog");
    place(dCat, tVenues, 40, 40, 275, tableHeight(tVenues), 1);
    place(dCat, tEvents, 465, 40, 355, tableHeight(tEvents), 1);
    place(dCat, tEvStaff, 975, 95, 275, tableHeight(tEvStaff), 1);
    routeLink(dCat, fkEvVen, "390:-190;", "Mode=3;TREE=OS;");
    routeLink(dCat, fkStEv, "895:-190;", "Mode=3;TREE=OS;");
    exportPng(dCat, "15_ER_Catalog.png");

    // --- 7.3 tickethub_inventory ---
    var tZones = addTable(pkg, "inventory_zones", "Esquema tickethub_inventory");
    addCol(tZones, "id", "BIGINT UNSIGNED", true, true);
    addCol(tZones, "event_id", "BIGINT UNSIGNED", true, false);
    addCol(tZones, "name", "VARCHAR(80)", true, false);
    addCol(tZones, "type", "ENUM('NUMBERED','GENERAL')", true, false);
    addCol(tZones, "price", "DECIMAL(10,2)", true, false);
    addCol(tZones, "capacity", "INT UNSIGNED", true, false);
    addCol(tZones, "reserved_count", "INT UNSIGNED", true, false);
    addCol(tZones, "sold_count", "INT UNSIGNED", true, false);
    addConstraint(tZones, "PK_zones", "PK", ["id"]);

    var tReservations = addTable(pkg, "inventory_reservations", "Esquema tickethub_inventory");
    addCol(tReservations, "id", "BIGINT UNSIGNED", true, true);
    addCol(tReservations, "user_id", "BIGINT UNSIGNED", true, false);
    addCol(tReservations, "event_id", "BIGINT UNSIGNED", true, false);
    addCol(tReservations, "status", "ENUM('ACTIVE','CONFIRMED','CANCELLED','EXPIRED')", true, false);
    addCol(tReservations, "purchase_id", "BIGINT UNSIGNED", false, false);
    addCol(tReservations, "expires_at", "DATETIME", true, false);
    addCol(tReservations, "active_user_id", "BIGINT UNSIGNED (GENERATED)", false, false);
    addConstraint(tReservations, "PK_reservations", "PK", ["id"]);
    addConstraint(tReservations, "uq_reservations_active_user", "unique", ["active_user_id"]);

    var tSeats = addTable(pkg, "inventory_seats", "Esquema tickethub_inventory");
    addCol(tSeats, "id", "BIGINT UNSIGNED", true, true);
    addCol(tSeats, "zone_id", "BIGINT UNSIGNED", true, false);
    addCol(tSeats, "row_label", "VARCHAR(10)", true, false);
    addCol(tSeats, "seat_number", "INT UNSIGNED", true, false);
    addCol(tSeats, "status", "ENUM('AVAILABLE','RESERVED','SOLD')", true, false);
    addCol(tSeats, "reservation_id", "BIGINT UNSIGNED", false, false);
    addConstraint(tSeats, "PK_seats", "PK", ["id"]);
    addConstraint(tSeats, "uq_seats_position", "unique", ["zone_id", "row_label", "seat_number"]);
    var fkSeatZ = addFk(tSeats, tZones, "fk_seats_zone", "zone_id", "0..*", "1");
    var fkSeatR = addFk(tSeats, tReservations, "fk_seats_reservation", "reservation_id", "0..*", "0..1");

    var tResItems = addTable(pkg, "inventory_reservation_items", "Esquema tickethub_inventory");
    addCol(tResItems, "id", "BIGINT UNSIGNED", true, true);
    addCol(tResItems, "reservation_id", "BIGINT UNSIGNED", true, false);
    addCol(tResItems, "zone_id", "BIGINT UNSIGNED", true, false);
    addCol(tResItems, "seat_id", "BIGINT UNSIGNED", false, false);
    addCol(tResItems, "quantity", "INT UNSIGNED", true, false);
    addCol(tResItems, "unit_price", "DECIMAL(10,2)", true, false);
    addConstraint(tResItems, "PK_reservation_items", "PK", ["id"]);
    var fkRiRes = addFk(tResItems, tReservations, "fk_res_items_res", "reservation_id", "1..*", "1");
    var fkRiZone = addFk(tResItems, tZones, "fk_res_items_zone", "zone_id", "0..*", "1");
    var fkRiSeat = addFk(tResItems, tSeats, "fk_res_items_seat", "seat_id", "0..*", "0..1");

    var dInv = addDiagram(pkg, "16_ER_Inventory", "Logical", "Modelo ER: tickethub_inventory");
    place(dInv, tZones, 40, 40, 275, tableHeight(tZones), 1);
    place(dInv, tReservations, 530, 40, 325, tableHeight(tReservations), 1);
    place(dInv, tSeats, 40, 420, 285, tableHeight(tSeats), 1);
    place(dInv, tResItems, 530, 420, 290, tableHeight(tResItems), 1);
    routeLink(dInv, fkSeatZ, "140:-350;", "Mode=3;TREE=OS;");
    routeLink(dInv, fkSeatR, "290:-470;390:-470;390:-205;530:-205;", "Mode=3;TREE=OS;");
    routeLink(dInv, fkRiRes, "690:-350;", "Mode=3;TREE=OS;");
    routeLink(dInv, fkRiZone, "580:-380;425:-380;425:-160;315:-160;", "Mode=3;TREE=OS;");
    routeLink(dInv, fkRiSeat, "425:-545;", "Mode=3;TREE=OS;");
    exportPng(dInv, "16_ER_Inventory.png");

    // --- 7.4 tickethub_purchase ---
    var tPurchases = addTable(pkg, "purchase_purchases", "Esquema tickethub_purchase");
    addCol(tPurchases, "id", "BIGINT UNSIGNED", true, true);
    addCol(tPurchases, "reservation_id", "BIGINT UNSIGNED", true, false);
    addCol(tPurchases, "user_id", "BIGINT UNSIGNED", true, false);
    addCol(tPurchases, "event_id", "BIGINT UNSIGNED", true, false);
    addCol(tPurchases, "subtotal", "DECIMAL(10,2)", false, false);
    addCol(tPurchases, "service_fee", "DECIMAL(10,2)", true, false);
    addCol(tPurchases, "tax_amount", "DECIMAL(10,2)", true, false);
    addCol(tPurchases, "total", "DECIMAL(10,2)", true, false);
    addCol(tPurchases, "currency", "ENUM('MXN')", true, false);
    addCol(tPurchases, "payment_provider", "VARCHAR(40)", true, false);
    addCol(tPurchases, "payment_reference", "VARCHAR(255)", false, false);
    addCol(tPurchases, "checkout_session_id", "VARCHAR(255)", false, false);
    addCol(tPurchases, "checkout_url", "VARCHAR(512)", false, false);
    addCol(tPurchases, "checkout_expires_at", "DATETIME", false, false);
    addCol(tPurchases, "status", "ENUM('CHECKOUT_PENDING','PAID','DECLINED')", true, false);
    addCol(tPurchases, "failed_attempts", "TINYINT UNSIGNED", true, false);
    addCol(tPurchases, "ticket_issuance", "ENUM('PENDING','ISSUED','FAILED')", false, false);
    addCol(tPurchases, "ticket_ids", "JSON", false, false);
    addConstraint(tPurchases, "PK_purchases", "PK", ["id"]);
    addConstraint(tPurchases, "uq_purchases_reservation", "unique", ["reservation_id"]);
    addConstraint(tPurchases, "uq_purchases_checkout_session", "unique", ["checkout_session_id"]);

    var tPurItems = addTable(pkg, "purchase_purchase_items", "Esquema tickethub_purchase");
    addCol(tPurItems, "id", "BIGINT UNSIGNED", true, true);
    addCol(tPurItems, "purchase_id", "BIGINT UNSIGNED", true, false);
    addCol(tPurItems, "zone_id", "BIGINT UNSIGNED", true, false);
    addCol(tPurItems, "seat_id", "BIGINT UNSIGNED", false, false);
    addCol(tPurItems, "quantity", "INT UNSIGNED", true, false);
    addCol(tPurItems, "unit_price", "DECIMAL(10,2)", true, false);
    addCol(tPurItems, "item_key", "VARCHAR(30) (GENERATED)", true, false);
    addConstraint(tPurItems, "PK_purchase_items", "PK", ["id"]);
    var fkPiPur = addFk(tPurItems, tPurchases, "fk_purchase_items_purchase", "purchase_id", "1..*", "1");

    var tAttempts = addTable(pkg, "purchase_payment_attempts", "Esquema tickethub_purchase");
    addCol(tAttempts, "id", "BIGINT UNSIGNED", true, true);
    addCol(tAttempts, "purchase_id", "BIGINT UNSIGNED", true, false);
    addCol(tAttempts, "reservation_id", "BIGINT UNSIGNED", true, false);
    addCol(tAttempts, "attempt", "TINYINT UNSIGNED", true, false);
    addCol(tAttempts, "idempotency_key", "VARCHAR(100)", true, false);
    addCol(tAttempts, "amount_cents", "INT UNSIGNED", true, false);
    addCol(tAttempts, "provider_reference", "VARCHAR(255)", false, false);
    addCol(tAttempts, "status", "ENUM('PENDING','AUTHORIZED','CAPTURED','DECLINED',...)", true, false);
    addCol(tAttempts, "recovery_attempts", "SMALLINT UNSIGNED", true, false);
    addConstraint(tAttempts, "PK_payment_attempts", "PK", ["id"]);
    addConstraint(tAttempts, "uq_payment_attempts_key", "unique", ["idempotency_key"]);
    var fkPaPur = addFk(tAttempts, tPurchases, "fk_payment_attempts_purchase", "purchase_id", "0..*", "1");

    var dPur = addDiagram(pkg, "17_ER_Purchase", "Logical", "Modelo ER: tickethub_purchase");
    place(dPur, tPurchases, 40, 40, 340, tableHeight(tPurchases), 1);
    place(dPur, tPurItems, 560, 40, 290, tableHeight(tPurItems), 1);
    place(dPur, tAttempts, 560, 340, 320, tableHeight(tAttempts), 1);
    routeLink(dPur, fkPiPur, "470:-145;", "Mode=3;TREE=OS;");
    routeLink(dPur, fkPaPur, "470:-440;470:-310;", "Mode=3;TREE=OS;");
    exportPng(dPur, "17_ER_Purchase.png");

    // --- 7.5 tickethub_ticket ---
    var tTickets = addTable(pkg, "ticket_tickets", "Esquema tickethub_ticket");
    addCol(tTickets, "id", "CHAR(36) UUID", true, true);
    addCol(tTickets, "purchase_id", "BIGINT UNSIGNED", true, false);
    addCol(tTickets, "user_id", "BIGINT UNSIGNED", true, false);
    addCol(tTickets, "event_id", "BIGINT UNSIGNED", true, false);
    addCol(tTickets, "zone_id", "BIGINT UNSIGNED", true, false);
    addCol(tTickets, "seat_id", "BIGINT UNSIGNED", false, false);
    addCol(tTickets, "signed_token", "VARCHAR(2048)", true, false);
    addCol(tTickets, "qr_key", "VARCHAR(255)", true, false);
    addCol(tTickets, "access_gate", "VARCHAR(80)", false, false);
    addCol(tTickets, "status", "ENUM('VALID','USED','CANCELLED')", true, false);
    addCol(tTickets, "used_at", "DATETIME", false, false);
    addCol(tTickets, "validated_by", "BIGINT UNSIGNED", false, false);
    addCol(tTickets, "issued_at", "DATETIME", true, false);
    addConstraint(tTickets, "PK_tickets", "PK", ["id"]);
    addConstraint(tTickets, "uq_tickets_seat", "unique", ["seat_id"]);

    var dTkt = addDiagram(pkg, "18_ER_Ticket", "Logical", "Modelo ER: tickethub_ticket");
    place(dTkt, tTickets, 100, 40, 330, tableHeight(tTickets), 1);
    exportPng(dTkt, "18_ER_Ticket.png");

    // --- 7.6 Vista Panoramica ER Completo (Referencias logicas entre esquemas) ---
    var dFull = addDiagram(pkg, "19_ER_Completo_TicketHub", "Logical",
        "Vista panor\u00e1mica de los 5 esquemas MySQL aislados y sus referencias l\u00f3gicas HTTP.");

    // Alturas calculadas dinamicamente con separacion vertical >= 110 px y horizontal >= 150 px
    var yCol1R2 = 60 + tableHeight(tUsers) + 115;
    place(dFull, tUsers, 70, 60, 305, tableHeight(tUsers), 1);
    place(dFull, tTokens, 70, yCol1R2, 275, tableHeight(tTokens), 1);

    var yCol2R2 = 60 + tableHeight(tVenues) + 110;
    var yCol2R3 = yCol2R2 + tableHeight(tEvents) + 110;
    place(dFull, tVenues, 520, 60, 275, tableHeight(tVenues), 1);
    place(dFull, tEvents, 520, yCol2R2, 340, tableHeight(tEvents), 1);
    place(dFull, tEvStaff, 520, yCol2R3, 275, tableHeight(tEvStaff), 1);

    var yCol3R2 = 60 + tableHeight(tZones) + 110;
    var yCol3R3 = yCol3R2 + tableHeight(tReservations) + 110;
    var yCol3R4 = yCol3R3 + tableHeight(tSeats) + 110;
    place(dFull, tZones, 1020, 60, 275, tableHeight(tZones), 1);
    place(dFull, tReservations, 1020, yCol3R2, 315, tableHeight(tReservations), 1);
    place(dFull, tSeats, 1020, yCol3R3, 285, tableHeight(tSeats), 1);
    place(dFull, tResItems, 1020, yCol3R4, 285, tableHeight(tResItems), 1);

    var yCol4R2 = 60 + tableHeight(tPurchases) + 110;
    var yCol4R3 = yCol4R2 + tableHeight(tPurItems) + 110;
    place(dFull, tPurchases, 1495, 60, 330, tableHeight(tPurchases), 1);
    place(dFull, tPurItems, 1495, yCol4R2, 285, tableHeight(tPurItems), 1);
    place(dFull, tAttempts, 1495, yCol4R3, 310, tableHeight(tAttempts), 1);

    place(dFull, tTickets, 1980, 150, 315, tableHeight(tTickets), 1);

    // Dependencias logicas entre esquemas (sin FK fisica entre BDs)
    var ld1 = connect(tEvents, tUsers, "Dependency", "organizer_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld2 = connect(tEvStaff, tUsers, "Dependency", "user_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld3 = connect(tZones, tEvents, "Dependency", "event_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld4 = connect(tReservations, tUsers, "Dependency", "user_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld5 = connect(tReservations, tEvents, "Dependency", "event_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld6 = connect(tPurchases, tReservations, "Dependency", "reservation_id 1:1 (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld7 = connect(tTickets, tPurchases, "Dependency", "purchase_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");
    var ld8 = connect(tTickets, tSeats, "Dependency", "seat_id (l\u00f3gica)", "l\u00f3gica", "Source -> Destination");

    routeLink(dFull, fkUserEmp, "25:-200;25:-20;210:-20;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkSeatZ, "965:-860;965:-180;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkSeatR, "1160:-695;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkRiRes, "1375:-1210;1375:-530;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkRiZone, "935:-1260;935:-210;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkRiSeat, "1160:-1085;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkPiPur, "1640:-480;", "Mode=3;TREE=OS;");
    routeLink(dFull, fkPaPur, "1445:-920;1445:-320;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld1, "445:-480;445:-310;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld2, "445:-960;445:-380;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld3, "965:-180;965:-480;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld4, "1180:-30;1180:-15;250:-15;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld5, "940:-540;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld6, "1415:-310;1415:-490;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld7, "1905:-280;", "Mode=3;TREE=OS;");
    routeLink(dFull, ld8, "1905:-380;1905:-890;1335:-890;", "Mode=3;TREE=OS;");
    routeAllOrthogonal(dFull, "Mode=3;TREE=OS;");

    exportPng(dFull, "19_ER_Completo_TicketHub.png");
}

var Repository;

function main() {
    var externalCom = false;
    if (typeof Repository === "undefined" || Repository == null) {
        try {
            Repository = new ActiveXObject("EA.Repository");
            if (!Repository.OpenFile(DEFAULT_EAPX)) {
                log("No se pudo abrir el archivo EA: " + DEFAULT_EAPX);
                return;
            }
            externalCom = true;
        } catch (e) {
            log("Este script debe ejecutarse dentro de Enterprise Architect o con EA COM disponible: " + e.message);
            return;
        }
    }

    try {
        if (Repository.Models.Count === 0) {
            log("Error: abre o crea primero un proyecto (.qea / .eapx) en Enterprise Architect.");
            return;
        }

        ensureDirectory(EXPORT_DIR);
        var model = Repository.Models.GetAt(0);
        log("Iniciando generaci\u00f3n de diagramas TicketHub en modelo: " + model.Name);

        removeExistingPackage(model, ROOT_PACKAGE_NAME);
        var rootPkg = addPkg(model, ROOT_PACKAGE_NAME);

        buildContextDiagram(rootPkg);
        buildUseCaseDiagrams(rootPkg);
        buildClassDiagram(rootPkg);
        buildComponentDiagram(rootPkg);
        buildSequenceDiagrams(rootPkg);
        buildDeploymentDiagram(rootPkg);
        buildDataModelDiagrams(rootPkg);

        Repository.RefreshModelView(0);
        log("Proceso terminado. Diagramas exportados en PNG: " + exportedCount + " / 19 en " + EXPORT_DIR);
    } finally {
        if (externalCom) {
            try { Repository.CloseFile(); } catch (e1) {}
            try { Repository.Exit(); } catch (e2) {}
        }
    }
}

main();
