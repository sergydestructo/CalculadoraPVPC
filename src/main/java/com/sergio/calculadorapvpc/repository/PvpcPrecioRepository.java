package com.sergio.calculadorapvpc.repository;

import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import jakarta.annotation.PostConstruct;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistencia de los precios PVPC descargados de ESIOS.
 *
 * <p>Los precios se guardan en UTC (segundos desde epoch) para que no haya ambigüedades
 * en los cambios de hora. La consulta por mes calcula el rango UTC a partir de la zona
 * horaria de Madrid.</p>
 */
@Repository
public class PvpcPrecioRepository {

    private final JdbcTemplate jdbcTemplate;

    public PvpcPrecioRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    void configurarSqlite() {
        // WAL permite leer mientras se escribe y NORMAL reduce los fsync por transacción.
        jdbcTemplate.execute("PRAGMA journal_mode=WAL");
        jdbcTemplate.execute("PRAGMA synchronous=NORMAL");
        jdbcTemplate.execute("PRAGMA busy_timeout=5000");
    }

    @Transactional
    public void guardarTodos(long geoId, List<PrecioPvpc> precios) {
        if (precios.isEmpty()) {
            return;
        }

        String sql = """
                INSERT INTO pvpc_precios (geo_id, fecha_hora_utc, precio_eur_kwh, fuente, actualizado_en)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (geo_id, fecha_hora_utc) DO UPDATE SET
                    precio_eur_kwh = excluded.precio_eur_kwh,
                    fuente = excluded.fuente,
                    actualizado_en = excluded.actualizado_en
                """;

        long actualizadoEn = Instant.now().getEpochSecond();

        jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                PrecioPvpc precio = precios.get(i);
                ps.setLong(1, geoId);
                ps.setLong(2, precio.instante().getEpochSecond());
                ps.setDouble(3, precio.precioEurKwh());
                ps.setString(4, precio.fuente());
                ps.setLong(5, actualizadoEn);
            }

            @Override
            public int getBatchSize() {
                return precios.size();
            }
        });
    }

    public List<PrecioPvpc> buscarMes(long geoId, YearMonth mes, ZoneId zonaHoraria) {
        long inicio = mes.atDay(1).atStartOfDay(zonaHoraria).toEpochSecond();
        long fin = mes.plusMonths(1).atDay(1).atStartOfDay(zonaHoraria).toEpochSecond();

        String sql = """
                SELECT fecha_hora_utc, precio_eur_kwh, fuente
                FROM pvpc_precios
                WHERE geo_id = ? AND fecha_hora_utc >= ? AND fecha_hora_utc < ?
                ORDER BY fecha_hora_utc
                """;

        return jdbcTemplate.query(sql,
                (rs, rowNum) -> new PrecioPvpc(
                        Instant.ofEpochSecond(rs.getLong("fecha_hora_utc")),
                        rs.getDouble("precio_eur_kwh"),
                        rs.getString("fuente")
                ),
                geoId, inicio, fin);
    }
}
