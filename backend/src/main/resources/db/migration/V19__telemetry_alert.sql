create table telemetry_alert (
    id uuid primary key,
    vehicle_code varchar(64) not null,
    hub_id varchar(64),
    detected_at timestamptz not null,
    acknowledged_by varchar(128),
    acknowledged_at timestamptz
);

create unique index uq_telemetry_alert_open_vehicle on telemetry_alert (vehicle_code) where acknowledged_at is null;
