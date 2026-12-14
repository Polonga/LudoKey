package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.dao.TransaccionDAO;
import com.pablo.gamestore.dao.VideojuegoDAO;
import com.pablo.gamestore.dao.jdbc.ClaveDigitalDAOImpl;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.dao.jdbc.ReservaDAOImpl;
import com.pablo.gamestore.dao.jdbc.TransaccionDAOImpl;
import com.pablo.gamestore.dao.jdbc.VideojuegoDAOImpl;
import com.pablo.gamestore.dto.MetricasDTO;
import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.security.SessionContext;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Herramientas del administrador (CU-02, RF-01, RF-02, RF-10, RN-04).
 * Todos los métodos públicos comprueban primero que la sesión es de administrador.
 */
public class AdminService extends ServicioBase {

    private static final Pattern FORMATO_CODIGO = Pattern.compile("^[A-Z0-9][A-Z0-9-]{4,49}$");
    private static final String ALFABETO_CODIGOS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // Sin 0/O ni 1/I para no confundir
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("9999.99");
    /** Límites que antes solo ponía la interfaz (auditoría SEC-08). */
    static final int MAX_SINOPSIS = 2000;
    static final int MAX_CODIGOS_POR_LOTE = 500;
    static final int MAX_CODIGOS_GENERADOS = 100;
    static final int MAX_TRANSACCIONES_LISTADO = 500;

    private final VideojuegoDAO videojuegoDAO;
    private final ClaveDigitalDAO claveDigitalDAO;
    private final ReservaDAO reservaDAO;
    private final ClienteDAO clienteDAO;
    private final TransaccionDAO transaccionDAO;
    private final AsignadorReservas asignadorReservas;

    public AdminService() {
        this(new VideojuegoDAOImpl(), new ClaveDigitalDAOImpl(), new ReservaDAOImpl(),
                new ClienteDAOImpl(), new TransaccionDAOImpl());
    }

    public AdminService(VideojuegoDAO videojuegoDAO, ClaveDigitalDAO claveDigitalDAO, ReservaDAO reservaDAO,
                        ClienteDAO clienteDAO, TransaccionDAO transaccionDAO) {
        this.videojuegoDAO = videojuegoDAO;
        this.claveDigitalDAO = claveDigitalDAO;
        this.reservaDAO = reservaDAO;
        this.clienteDAO = clienteDAO;
        this.transaccionDAO = transaccionDAO;
        this.asignadorReservas = new AsignadorReservas(reservaDAO);
    }

    // ------------------------------------------------------------------
    // RF-01 Gestión del catálogo
    // ------------------------------------------------------------------

    public List<Videojuego> getCatalogoCompleto() {
        SessionContext.exigirAdmin();
        return leer(conn -> videojuegoDAO.findAll(conn, false));
    }

    public OperationResult<Videojuego> crearVideojuego(Videojuego v) {
        return ejecutar(() -> {
            SessionContext.exigirAdmin();
            normalizarYValidar(v);
            v.setActivo(true);
            enTransaccion(conn -> {
                comprobarTituloUnico(conn, v);
                return videojuegoDAO.insert(conn, v);
            });
            return OperationResult.ok("\"" + v.getTitulo() + "\" añadido al catálogo.", v);
        });
    }

    public OperationResult<Videojuego> actualizarVideojuego(Videojuego v) {
        return ejecutar(() -> {
            SessionContext.exigirAdmin();
            normalizarYValidar(v);
            enTransaccion(conn -> {
                comprobarTituloUnico(conn, v);
                if (!videojuegoDAO.update(conn, v)) {
                    throw new BusinessException("El videojuego ya no existe.");
                }
                return null;
            });
            return OperationResult.ok("Ficha de \"" + v.getTitulo() + "\" actualizada.", v);
        });
    }

    /** Baja lógica: deja de aparecer en la tienda, pero se conserva su historial y las licencias vendidas. */
    public OperationResult<Void> darDeBaja(int videojuegoId) {
        return ejecutar(() -> {
            SessionContext.exigirAdmin();
            boolean ok = enTransaccion(conn -> videojuegoDAO.bajaLogica(conn, videojuegoId));
            return ok ? OperationResult.ok("Videojuego dado de baja del catálogo.")
                    : OperationResult.error("No se encontró el videojuego.");
        });
    }

    private void normalizarYValidar(Videojuego v) {
        v.setTitulo(v.getTitulo() == null ? "" : v.getTitulo().trim());
        v.setGenero(v.getGenero() == null ? "" : v.getGenero().trim());
        v.setSinopsis(v.getSinopsis() == null ? null : v.getSinopsis().trim());

        if (v.getTitulo().isEmpty() || v.getTitulo().length() > 150) {
            throw new BusinessException("El título es obligatorio (máximo 150 caracteres).");
        }
        if (v.getGenero().isEmpty() || v.getGenero().length() > 50) {
            throw new BusinessException("El género es obligatorio (máximo 50 caracteres).");
        }
        if (v.getSinopsis() != null && v.getSinopsis().length() > MAX_SINOPSIS) {
            throw new BusinessException("La sinopsis no puede superar los " + MAX_SINOPSIS + " caracteres.");
        }
        if (!ReglasNegocio.esPegiValido(v.getPegi())) {
            throw new BusinessException("La clasificación PEGI debe ser 3, 7, 12, 16 o 18.");
        }
        validarPrecio(v.getPrecioVenta(), "El precio de compra");
        validarPrecio(v.getPrecioAlquilerSemana(), "La tarifa semanal de alquiler");
    }

    private void validarPrecio(BigDecimal precio, String campo) {
        if (precio == null || precio.signum() <= 0 || precio.compareTo(PRECIO_MAXIMO) > 0) {
            throw new BusinessException(campo + " debe estar entre 0,01 € y 9.999,99 €.");
        }
        if (precio.stripTrailingZeros().scale() > 2) {
            throw new BusinessException(campo + " no puede tener más de 2 decimales.");
        }
    }

    private void comprobarTituloUnico(java.sql.Connection conn, Videojuego v) throws java.sql.SQLException {
        if (videojuegoDAO.existeTitulo(conn, v.getTitulo(), v.getId())) {
            throw new BusinessException("Ya existe un videojuego con el título \"" + v.getTitulo() + "\".");
        }
    }

    // ------------------------------------------------------------------
    // RF-02 Almacén de claves + RN-04 asignación prioritaria a reservas
    // ------------------------------------------------------------------

    public List<ClaveDigital> getClaves(int videojuegoId) {
        SessionContext.exigirAdmin();
        return leer(conn -> claveDigitalDAO.findByVideojuego(conn, videojuegoId));
    }

    /**
     * CU-02: inyecta un lote de claves. Todo o nada: si un solo código es inválido o está
     * repetido (CL-03) no se guarda ninguno. Después, cada clave nueva se aparta para el
     * siguiente cliente de la cola de reservas (RN-04), si lo hay.
     */
    public OperationResult<Integer> cargarLoteClaves(int videojuegoId, List<String> codigosTexto) {
        return ejecutar(() -> {
            SessionContext.exigirAdmin();
            List<String> codigos = normalizarCodigos(codigosTexto);

            int[] apartadas = {0};
            enTransaccion(conn -> {
                videojuegoDAO.findById(conn, videojuegoId)
                        .orElseThrow(() -> new BusinessException("El videojuego no existe."));
                Set<String> repetidosEnBd = claveDigitalDAO.findCodigosExistentes(conn, codigos);
                if (!repetidosEnBd.isEmpty()) {
                    throw new BusinessException("Estos códigos ya existen en el almacén (CL-03): "
                            + String.join(", ", repetidosEnBd));
                }
                for (String codigo : codigos) {
                    int claveId = claveDigitalDAO.insert(conn, videojuegoId, codigo);
                    if (asignadorReservas.asignarClaveLibre(conn, videojuegoId, claveId).isPresent()) {
                        apartadas[0]++;
                    }
                }
                return null;
            });

            String mensaje = codigos.size() + " claves añadidas al almacén.";
            if (apartadas[0] > 0) {
                mensaje += " " + apartadas[0] + " se han apartado para clientes de la lista de espera (RN-04).";
            }
            return OperationResult.ok(mensaje, codigos.size());
        });
    }

    private List<String> normalizarCodigos(List<String> codigosTexto) {
        if (codigosTexto == null) {
            throw new BusinessException("Introduce al menos un código de activación.");
        }
        Set<String> unicos = new LinkedHashSet<>();
        List<String> duplicadosEnLote = new ArrayList<>();
        for (String bruto : codigosTexto) {
            String codigo = bruto == null ? "" : bruto.trim().toUpperCase(Locale.ROOT);
            if (codigo.isEmpty()) {
                continue;
            }
            if (!FORMATO_CODIGO.matcher(codigo).matches()) {
                throw new BusinessException("Código no válido: \"" + codigo
                        + "\". Usa entre 5 y 50 letras, números o guiones.");
            }
            if (!unicos.add(codigo)) {
                duplicadosEnLote.add(codigo);
            }
        }
        if (!duplicadosEnLote.isEmpty()) {
            throw new BusinessException("Códigos repetidos dentro del lote: " + String.join(", ", duplicadosEnLote));
        }
        if (unicos.isEmpty()) {
            throw new BusinessException("Introduce al menos un código de activación.");
        }
        if (unicos.size() > MAX_CODIGOS_POR_LOTE) {
            throw new BusinessException("Un lote puede tener como máximo " + MAX_CODIGOS_POR_LOTE + " códigos.");
        }
        return new ArrayList<>(unicos);
    }

    /** Genera códigos aleatorios con el formato XX-XXXX-XXXX-XXXX (prefijo = iniciales del título). */
    public List<String> generarCodigosAleatorios(String titulo, int cantidad) {
        SessionContext.exigirAdmin();
        if (titulo == null || titulo.isBlank()) {
            throw new BusinessException("Selecciona un videojuego para generar sus códigos.");
        }
        if (cantidad < 1 || cantidad > MAX_CODIGOS_GENERADOS) {
            throw new BusinessException("Se pueden generar entre 1 y " + MAX_CODIGOS_GENERADOS + " códigos de una vez.");
        }
        String prefijo = prefijoDesdeTitulo(titulo);
        Set<String> codigos = new LinkedHashSet<>();
        while (codigos.size() < cantidad) {
            codigos.add(prefijo + "-" + bloque() + "-" + bloque() + "-" + bloque());
        }
        return new ArrayList<>(codigos);
    }

    private static String prefijoDesdeTitulo(String titulo) {
        StringBuilder sb = new StringBuilder();
        for (String palabra : titulo.replaceAll("['’]", "").replaceAll("[^A-Za-z0-9 ]", " ").trim().toUpperCase(Locale.ROOT).split("\\s+")) {
            if (!palabra.isEmpty() && sb.length() < 3) {
                sb.append(palabra.charAt(0));
            }
        }
        while (sb.length() < 2) {
            sb.append('G');
        }
        return sb.toString();
    }

    private static String bloque() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(ALFABETO_CODIGOS.charAt(RANDOM.nextInt(ALFABETO_CODIGOS.length())));
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Cola de reservas, cuentas y métricas
    // ------------------------------------------------------------------

    public List<Reserva> getReservasPendientes() {
        SessionContext.exigirAdmin();
        return leer(reservaDAO::findPendientes);
    }

    public List<Cliente> getClientes() {
        SessionContext.exigirAdmin();
        return leer(clienteDAO::findAll);
    }

    /** RN-03: el administrador regulariza la cuenta de un cliente sancionado. */
    public OperationResult<Void> levantarSancion(int clienteId) {
        return ejecutar(() -> {
            SessionContext.exigirAdmin();
            boolean ok = enTransaccion(conn -> clienteDAO.setSancionado(conn, clienteId, false));
            return ok ? OperationResult.ok("Restricción levantada: el cliente vuelve a poder alquilar.")
                    : OperationResult.error("No se encontró el cliente.");
        });
    }

    public List<Transaccion> getUltimasTransacciones(int limite) {
        SessionContext.exigirAdmin();
        int limiteSeguro = Math.max(1, Math.min(limite, MAX_TRANSACCIONES_LISTADO));
        return leer(conn -> transaccionDAO.findUltimas(conn, limiteSeguro));
    }

    public MetricasDTO getMetricas() {
        SessionContext.exigirAdmin();
        return leer(conn -> {
            BigDecimal ventas = transaccionDAO.sumarTotal(conn, TipoTransaccion.VENTA);
            BigDecimal alquileres = transaccionDAO.sumarTotal(conn, TipoTransaccion.ALQUILER);
            List<Cliente> clientes = clienteDAO.findAll(conn);
            Map<EstadoClave, Integer> claves = claveDigitalDAO.contarPorEstado(conn);
            int juegosActivos = (int) videojuegoDAO.findAll(conn, false).stream().filter(Videojuego::isActivo).count();
            // Las claves apartadas para una reserva siguen en DISPONIBLE, pero ya no están a la venta
            int apartadas = reservaDAO.contarClavesApartadas(conn);
            return new MetricasDTO(
                    ventas.add(alquileres), ventas, alquileres,
                    transaccionDAO.contar(conn, TipoTransaccion.VENTA),
                    transaccionDAO.contar(conn, TipoTransaccion.ALQUILER),
                    juegosActivos,
                    clientes.size(),
                    (int) clientes.stream().filter(Cliente::isSancionado).count(),
                    claves.get(EstadoClave.DISPONIBLE) - apartadas,
                    apartadas,
                    claves.get(EstadoClave.ASIGNADA),
                    claves.get(EstadoClave.EN_ALQUILER),
                    reservaDAO.contarPendientes(conn));
        });
    }
}
