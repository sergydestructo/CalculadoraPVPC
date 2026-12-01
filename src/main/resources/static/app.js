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
