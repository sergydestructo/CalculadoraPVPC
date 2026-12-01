CREATE TABLE IF NOT EXISTS pvpc_precios (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    geo_id INTEGER NOT NULL,
    fecha_hora_utc INTEGER NOT NULL,
    precio_eur_kwh REAL NOT NULL,
    fuente TEXT NOT NULL,
    actualizado_en INTEGER NOT NULL,
    UNIQUE (geo_id, fecha_hora_utc)
);

CREATE INDEX IF NOT EXISTS idx_pvpc_precios_geo_fecha
    ON pvpc_precios (geo_id, fecha_hora_utc);
