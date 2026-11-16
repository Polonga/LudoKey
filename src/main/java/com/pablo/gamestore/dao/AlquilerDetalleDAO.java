package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.EstadoLicencia;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AlquilerDetalleDAO {
    int save(AlquilerDetalle detalle, Connection conn);
    Optional<AlquilerDetalle> findById(int id);
    Optional<AlquilerDetalle> findByTransaccionId(int transaccionId);
    List<AlquilerDetalle> findByCliente(int clienteId);
    int countAlquileresActivosCliente(int clienteId);
    boolean tieneLicenciaActiva(int clienteId, int videojuegoId);
    boolean actualizarFechaLimiteYEstado(int alquilerId, LocalDateTime nuevaFecha, BigDecimal recargo, EstadoLicencia estado, Connection conn);
    boolean actualizarEstado(int alquilerId, EstadoLicencia estado, Connection conn);
    List<AlquilerDetalle> findVencidosOEnCortesia();
}
