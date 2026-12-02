package com.pablo.gamestore.dao.jdbc;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Métodos comunes a todos los DAO JDBC.
 *
 * Antes cada método de cada DAO repetía el mismo bloque: comprobar si la conexión
 * venía de fuera, abrir otra si no, PreparedStatement, try/catch, System.err y
 * finally con close. Ahora ese código está una sola vez aquí y cada DAO solo
 * escribe su SQL y cómo convertir una fila en objeto.
 *
 * Los métodos lanzan SQLException: el DAO NO decide qué hacer con un error,
 * lo decide el servicio (normalmente deshacer la transacción).
 */
abstract class JdbcDAO {

    /** Convierte la fila actual de un ResultSet en un objeto. */
    @FunctionalInterface
    protected interface Mapeador<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    protected <T> List<T> consultarLista(Connection conn, String sql, Mapeador<T> mapeador, Object... params)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            asignarParametros(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapeador.mapear(rs));
                }
                return lista;
            }
        }
    }

    protected <T> Optional<T> consultarUno(Connection conn, String sql, Mapeador<T> mapeador, Object... params)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            asignarParametros(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                // ofNullable: una función como SUM() devuelve NULL si no hay filas que sumar
                return rs.next() ? Optional.ofNullable(mapeador.mapear(rs)) : Optional.empty();
            }
        }
    }

    protected int consultarEntero(Connection conn, String sql, Object... params) throws SQLException {
        return consultarUno(conn, sql, rs -> rs.getInt(1), params).orElse(0);
    }

    protected BigDecimal consultarDecimal(Connection conn, String sql, Object... params) throws SQLException {
        return consultarUno(conn, sql, rs -> rs.getBigDecimal(1), params)
                .orElse(BigDecimal.ZERO);
    }

    /** Ejecuta INSERT/UPDATE/DELETE y devuelve el número de filas afectadas. */
    protected int actualizar(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            asignarParametros(ps, params);
            return ps.executeUpdate();
        }
    }

    /** Ejecuta un INSERT y devuelve el id autogenerado. */
    protected int insertar(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            asignarParametros(ps, params);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        throw new SQLException("La base de datos no devolvió el id generado");
    }

    private void asignarParametros(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            int pos = i + 1;
            if (p == null) {
                ps.setNull(pos, Types.NULL);
            } else if (p instanceof LocalDateTime fecha) {
                ps.setTimestamp(pos, Timestamp.valueOf(fecha));
            } else if (p instanceof Enum<?> valor) {
                ps.setString(pos, valor.name());
            } else {
                ps.setObject(pos, p);
            }
        }
    }

    /** Lee un TIMESTAMP que puede ser NULL. */
    protected static LocalDateTime leerFecha(ResultSet rs, String columna) throws SQLException {
        Timestamp ts = rs.getTimestamp(columna);
        return ts == null ? null : ts.toLocalDateTime();
    }

    /** Lee un INT que puede ser NULL. */
    protected static Integer leerEnteroNulo(ResultSet rs, String columna) throws SQLException {
        int valor = rs.getInt(columna);
        return rs.wasNull() ? null : valor;
    }
}
