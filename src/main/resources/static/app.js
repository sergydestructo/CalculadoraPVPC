(() => {
    "use strict";

    const formulario = document.getElementById("formulario");
    const consumoInput = document.getElementById("consumo");
    const mesInput = document.getElementById("mes");
    const boton = document.getElementById("boton-calcular");
    const botonTexto = boton.querySelector(".boton-texto");
    const botonCargando = boton.querySelector(".boton-cargando");
    const error = document.getElementById("error");
    const resultados = document.getElementById("resultados");
    const avisoDemo = document.getElementById("aviso-demo");
    const estadoApi = document.getElementById("estado-api");
    const estadoApiTexto = document.getElementById("estado-api-texto");
    const grafico = document.getElementById("grafico");
    const tabla = document.getElementById("tabla-resultados");

    const formularioCsv = document.getElementById("formulario-csv");
    const archivoInput = document.getElementById("archivo-csv");
    const zonaArchivo = document.getElementById("zona-archivo");
    const archivoTexto = document.getElementById("archivo-csv-texto");
    const botonCsv = document.getElementById("boton-csv");
    const botonCsvTexto = botonCsv.querySelector(".boton-texto");
    const botonCsvCargando = botonCsv.querySelector(".boton-cargando");
    const errorCsv = document.getElementById("error-csv");
    const resultadosCsv = document.getElementById("resultados-csv");
    const tablaDias = document.getElementById("csv-tabla-dias");
    const tablaTramos = document.getElementById("csv-tabla-tramos");

    const MAX_TRAMOS_VISIBLES = 2000;
    const TAMANO_MAXIMO_BYTES = 5 * 1024 * 1024;
    let archivoSeleccionado = null;

    const formatoEur = new Intl.NumberFormat("es-ES", {
        style: "currency",
        currency: "EUR",
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });

    const formatoPrecio = new Intl.NumberFormat("es-ES", {
        minimumFractionDigits: 4,
        maximumFractionDigits: 4
    });

    const formatoConsumo = new Intl.NumberFormat("es-ES", {
        maximumFractionDigits: 2
    });

    const formatoPrecioHora = new Intl.NumberFormat("es-ES", {
        minimumFractionDigits: 5,
        maximumFractionDigits: 5
    });

    const formatoConsumoHora = new Intl.NumberFormat("es-ES", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 3
    });

    const formatoCosteHora = new Intl.NumberFormat("es-ES", {
        minimumFractionDigits: 4,
        maximumFractionDigits: 4
    });

    function mesActual() {
        const ahora = new Date();
        return `${ahora.getFullYear()}-${String(ahora.getMonth() + 1).padStart(2, "0")}`;
    }

    function inicializarMes() {
        const actual = mesActual();
        mesInput.value = actual;
        mesInput.max = actual;
    }

    async function cargarEstado() {
        try {
            const respuesta = await fetch("/api/estado", {headers: {Accept: "application/json"}});
            if (!respuesta.ok) {
                throw new Error("No se pudo consultar el estado");
            }
            const estado = await respuesta.json();
            const esDemo = !estado.tokenConfigurado;
            estadoApiTexto.textContent = esDemo ? "Modo demo" : "Token ESIOS configurado";
            estadoApi.classList.toggle("demo", esDemo);
            estadoApi.title = esDemo
                ? "No hay token de ESIOS configurado. Se usan precios simulados."
                : "Hay un token configurado. Si ESIOS no responde, se usará el modo demo.";
            avisoDemo.hidden = !esDemo;
        } catch (excepcion) {
            estadoApiTexto.textContent = "Estado no disponible";
            estadoApi.classList.add("demo");
        }
    }

    function mostrarError(mensaje) {
        error.textContent = mensaje;
        error.hidden = false;
    }

    function ocultarError() {
        error.hidden = true;
        error.textContent = "";
    }

    function bloquear(bloqueado) {
        boton.disabled = bloqueado;
        botonTexto.hidden = bloqueado;
        botonCargando.hidden = !bloqueado;
        formulario.setAttribute("aria-busy", String(bloqueado));
    }

    function crearBadge(fuente) {
        const badge = document.createElement("span");
        badge.className = "badge" + (fuente === "ESIOS" ? "" : " demo");
        badge.textContent = fuente === "ESIOS" ? "ESIOS" : "DEMO";
        return badge;
    }

    function pintarGrafico(datos, historico) {
        grafico.replaceChildren();

        const maximo = Math.max(...historico.map((item) => Math.max(0, item.costeEstimadoEur)), 0.01);

        historico.forEach((item) => {
            const esActual = item.mes === datos.mes;
            const barra = document.createElement("div");
            barra.className = "barra-mes" + (esActual ? " actual" : "");
            barra.title = `${item.etiqueta}: ${formatoEur.format(item.costeEstimadoEur)} con ${formatoPrecio.format(item.precioMedioEurKwh)} €/kWh`;

            const valor = document.createElement("span");
            valor.className = "barra-valor";
            valor.textContent = formatoEur.format(item.costeEstimadoEur);

            const pista = document.createElement("div");
            pista.className = "barra-pista";

            const relleno = document.createElement("div");
            relleno.className = "barra-relleno";
            const altura = Math.max(2, (Math.max(0, item.costeEstimadoEur) / maximo) * 100);
            relleno.style.height = `${altura}%`;
            pista.appendChild(relleno);

            const etiqueta = document.createElement("span");
            etiqueta.className = "barra-etiqueta";
            etiqueta.textContent = item.etiqueta;

            barra.append(valor, pista, etiqueta);
            grafico.appendChild(barra);
        });

        grafico.setAttribute(
            "aria-label",
            `Coste estimado por mes. ${historico.map((item) => `${item.etiqueta}: ${formatoEur.format(item.costeEstimadoEur)}`).join(". ")}.`
        );
    }

    function pintarTabla(datos, historico) {
        tabla.replaceChildren();

        historico.forEach((item) => {
            const fila = document.createElement("tr");
            if (item.mes === datos.mes) {
                fila.className = "actual";
            }

            const mes = document.createElement("td");
            mes.textContent = item.etiqueta;

            const precio = document.createElement("td");
            precio.textContent = `${formatoPrecio.format(item.precioMedioEurKwh)} €/kWh`;

            const coste = document.createElement("td");
            coste.textContent = formatoEur.format(item.costeEstimadoEur);

            const fuente = document.createElement("td");
            fuente.appendChild(crearBadge(item.fuente));

            fila.append(mes, precio, coste, fuente);
            tabla.appendChild(fila);
        });
    }

    function pintar(datos) {
        document.getElementById("mes-resultado").textContent = datos.etiqueta;
        document.getElementById("coste").textContent = formatoEur.format(datos.costeEstimadoEur);
        document.getElementById("consumo-resultado").textContent = formatoConsumo.format(datos.consumoKwh);
        document.getElementById("precio-medio").textContent = formatoPrecio.format(datos.precioMedioEurKwh);

        const fuente = document.getElementById("fuente");
        fuente.textContent = datos.fuente === "ESIOS" ? "Datos ESIOS" : "Datos demo";
        fuente.className = "badge" + (datos.fuente === "ESIOS" ? "" : " demo");

        const avisoResultado = document.getElementById("aviso-resultado");
        if (datos.fuente === "ESIOS") {
            avisoResultado.hidden = true;
            avisoResultado.textContent = "";
        } else {
            avisoResultado.textContent = "Este resultado usa precios simulados porque no se han podido obtener datos reales de ESIOS.";
            avisoResultado.hidden = false;
        }

        const actual = {
            mes: datos.mes,
            etiqueta: datos.etiqueta,
            precioMedioEurKwh: datos.precioMedioEurKwh,
            costeEstimadoEur: datos.costeEstimadoEur,
            fuente: datos.fuente
        };
        const historico = [...datos.historico, actual];

        pintarGrafico(datos, historico);
        pintarTabla(datos, historico);

        resultados.hidden = false;
        resultados.scrollIntoView({behavior: "smooth", block: "start"});
    }

    function crearBadgeFuente(fuente) {
        const normalizada = String(fuente || "").toUpperCase();
        const badge = document.createElement("span");
        let texto = "Sin precio";
        let clase = " demo";
        if (normalizada === "ESIOS") {
            texto = "ESIOS";
            clase = "";
        } else if (normalizada === "DEMO") {
            texto = "DEMO";
        } else if (normalizada === "MIXTA") {
            texto = "Mixta";
            clase = " mixta";
        }
        badge.className = "badge" + clase;
        badge.textContent = texto;
        return badge;
    }

    function crearCelda(texto) {
        const celda = document.createElement("td");
        celda.textContent = texto;
        return celda;
    }

    function mostrarErrorCsv(mensaje) {
        errorCsv.textContent = mensaje;
        errorCsv.hidden = false;
    }

    function ocultarErrorCsv() {
        errorCsv.hidden = true;
        errorCsv.textContent = "";
    }

    function bloquearCsv(bloqueado) {
        botonCsv.disabled = bloqueado;
        botonCsvTexto.hidden = bloqueado;
        botonCsvCargando.hidden = !bloqueado;
        formularioCsv.setAttribute("aria-busy", String(bloqueado));
    }

    function describirArchivo(archivo) {
        if (!archivo) {
            return "Arrastra el CSV aquí o pulsa para elegirlo";
        }
        const kilobytes = archivo.size / 1024;
        const tamano = kilobytes >= 1024
            ? `${(kilobytes / 1024).toFixed(1)} MB`
            : `${Math.max(0.1, kilobytes).toFixed(1)} KB`;
        return `${archivo.name} · ${tamano}`;
    }

    function seleccionarArchivo(archivo) {
        archivoSeleccionado = archivo || null;
        archivoTexto.textContent = describirArchivo(archivoSeleccionado);
        zonaArchivo.classList.toggle("con-archivo", Boolean(archivoSeleccionado));
        ocultarErrorCsv();
    }

    function pintarDias(dias) {
        tablaDias.replaceChildren();
        const fragmento = document.createDocumentFragment();

        dias.forEach((dia) => {
            const fila = document.createElement("tr");
            fila.append(
                crearCelda(dia.etiqueta),
                crearCelda(`${formatoConsumo.format(dia.consumoKwh)} kWh`),
                crearCelda(`${formatoPrecioHora.format(dia.precioMedioEurKwh)} €/kWh`),
                crearCelda(formatoEur.format(dia.costeEur)),
                crearCelda(`${dia.horasConPrecio} / ${dia.horas}`)
            );
            fragmento.appendChild(fila);
        });

        tablaDias.appendChild(fragmento);
    }

    function pintarTramos(tramos, total) {
        tablaTramos.replaceChildren();
        const visibles = tramos.slice(0, MAX_TRAMOS_VISIBLES);
        const fragmento = document.createDocumentFragment();

        visibles.forEach((tramo) => {
            const fila = document.createElement("tr");
            const sinPrecio = tramo.precioEurKwh === null || tramo.precioEurKwh === undefined;
            if (sinPrecio) {
                fila.className = "sin-precio";
            }

            const precio = sinPrecio ? "—" : `${formatoPrecioHora.format(tramo.precioEurKwh)} €/kWh`;
            const coste = tramo.costeEur === null || tramo.costeEur === undefined
                ? "—"
                : `${formatoCosteHora.format(tramo.costeEur)} €`;

            const celdaFuente = document.createElement("td");
            if (tramo.fuente) {
                celdaFuente.appendChild(crearBadgeFuente(tramo.fuente));
            } else {
                celdaFuente.textContent = "—";
            }

            fila.append(
                crearCelda(tramo.etiqueta),
                crearCelda(`${formatoConsumoHora.format(tramo.consumoKwh)} kWh`),
                crearCelda(precio),
                crearCelda(coste),
                celdaFuente
            );
            fragmento.appendChild(fila);
        });

        tablaTramos.appendChild(fragmento);

        const nota = document.getElementById("csv-detalle-nota");
        if (total > visibles.length) {
            nota.textContent = `Mostrando ${visibles.length} de ${total} tramos`;
            nota.hidden = false;
        } else {
            nota.hidden = true;
            nota.textContent = "";
        }
    }

    function pintarCsv(datos) {
        document.getElementById("csv-archivo").textContent = datos.archivo;
        document.getElementById("csv-coste").textContent = formatoEur.format(datos.costeTotalEur);
        document.getElementById("csv-consumo").textContent = formatoConsumo.format(datos.consumoTotalKwh);
        document.getElementById("csv-horas").textContent = String(datos.horas);
        document.getElementById("csv-precio-medio").textContent = formatoPrecioHora.format(datos.precioMedioEurKwh);

        const badge = document.getElementById("csv-fuente");
        const normalizada = String(datos.fuente || "").toUpperCase();
        badge.textContent = normalizada === "ESIOS"
            ? "Datos ESIOS"
            : normalizada === "MIXTA"
                ? "Datos mixtos"
                : normalizada === "DEMO"
                    ? "Datos demo"
                    : "Sin precios";
        badge.className = "badge" + (normalizada === "ESIOS" ? "" : normalizada === "MIXTA" ? " mixta" : " demo");

        document.getElementById("csv-periodo").textContent =
            `Periodo: ${datos.desde} — ${datos.hasta} · ` +
            `${datos.horasConPrecio} de ${datos.horas} tramos con precio PVPC.`;

        const avisos = [];
        if (normalizada === "DEMO" || normalizada === "MIXTA") {
            avisos.push("Algunos tramos usan precios simulados porque ESIOS no estaba disponible o no hay token configurado.");
        }
        if (datos.horasSinPrecio > 0) {
            avisos.push(
                `${datos.horasSinPrecio} ${datos.horasSinPrecio === 1 ? "hora no tiene" : "horas no tienen"} ` +
                "precio PVPC disponible y no se incluyen en el total."
            );
        }
        const aviso = document.getElementById("csv-aviso");
        aviso.textContent = avisos.join(" ");
        aviso.hidden = avisos.length === 0;

        pintarDias(datos.dias);
        pintarTramos(datos.tramos, datos.horas);

        resultadosCsv.hidden = false;
        resultadosCsv.scrollIntoView({behavior: "smooth", block: "start"});
    }

    formularioCsv.addEventListener("submit", async (evento) => {
        evento.preventDefault();
        ocultarErrorCsv();

        const archivo = archivoSeleccionado || (archivoInput.files && archivoInput.files[0]);
        if (!archivo) {
            mostrarErrorCsv("Selecciona un archivo CSV con tu consumo horario.");
            return;
        }
        if (!/\.(csv|txt)$/i.test(archivo.name || "")) {
            mostrarErrorCsv("El archivo debe tener extensión .csv.");
            return;
        }
        if (archivo.size === 0) {
            mostrarErrorCsv("El archivo está vacío.");
            return;
        }
        if (archivo.size > TAMANO_MAXIMO_BYTES) {
            mostrarErrorCsv("El archivo supera el tamaño máximo de 5 MB.");
            return;
        }

        bloquearCsv(true);

        try {
            const cuerpo = new FormData();
            cuerpo.append("archivo", archivo, archivo.name);

            const respuesta = await fetch("/api/calcular-csv", {
                method: "POST",
                body: cuerpo,
                headers: {Accept: "application/json"}
            });

            if (!respuesta.ok) {
                let mensaje = "No se pudo calcular el coste del CSV.";
                try {
                    const errorApi = await respuesta.json();
                    if (errorApi && errorApi.mensaje) {
                        mensaje = errorApi.mensaje;
                    }
                } catch (ignorado) {
                    // La respuesta no era JSON; se mantiene el mensaje genérico.
                }
                throw new Error(mensaje);
            }

            pintarCsv(await respuesta.json());
        } catch (excepcion) {
            mostrarErrorCsv(excepcion.message || "No se pudo conectar con el servidor.");
        } finally {
            bloquearCsv(false);
        }
    });

    archivoInput.addEventListener("change", () => {
        seleccionarArchivo(archivoInput.files && archivoInput.files[0]);
    });

    ["dragenter", "dragover"].forEach((nombreEvento) => {
        zonaArchivo.addEventListener(nombreEvento, (evento) => {
            evento.preventDefault();
            zonaArchivo.classList.add("arrastrando");
        });
    });

    ["dragleave", "dragend"].forEach((nombreEvento) => {
        zonaArchivo.addEventListener(nombreEvento, () => {
            zonaArchivo.classList.remove("arrastrando");
        });
    });

    zonaArchivo.addEventListener("drop", (evento) => {
        evento.preventDefault();
        zonaArchivo.classList.remove("arrastrando");
        const archivo = evento.dataTransfer && evento.dataTransfer.files
            ? evento.dataTransfer.files[0]
            : null;
        if (archivo) {
            seleccionarArchivo(archivo);
        }
    });

    formulario.addEventListener("submit", async (evento) => {
        evento.preventDefault();
        ocultarError();

        const consumo = Number.parseFloat(consumoInput.value.replace(",", "."));
        if (!Number.isFinite(consumo) || consumo <= 0) {
            mostrarError("Introduce un consumo mensual mayor que cero.");
            consumoInput.focus();
            return;
        }

        const mes = mesInput.value || mesActual();
        if (!/^\d{4}-\d{2}$/.test(mes)) {
            mostrarError("Selecciona un mes válido.");
            mesInput.focus();
            return;
        }

        bloquear(true);

        try {
            const parametros = new URLSearchParams({
                consumoKwh: String(consumo),
                mes
            });

            const respuesta = await fetch(`/api/calcular?${parametros.toString()}`, {
                headers: {Accept: "application/json"}
            });

            if (!respuesta.ok) {
                let mensaje = "No se pudo realizar el cálculo.";
                try {
                    const cuerpo = await respuesta.json();
                    if (cuerpo && cuerpo.mensaje) {
                        mensaje = cuerpo.mensaje;
                    }
                } catch (ignorado) {
                    // La respuesta no era JSON; se mantiene el mensaje genérico.
                }
                throw new Error(mensaje);
            }

            const datos = await respuesta.json();
            pintar(datos);
        } catch (excepcion) {
            mostrarError(excepcion.message || "No se pudo conectar con el servidor.");
        } finally {
            bloquear(false);
        }
    });

    consumoInput.addEventListener("input", ocultarError);
    mesInput.addEventListener("input", ocultarError);

    inicializarMes();
    cargarEstado();
})();