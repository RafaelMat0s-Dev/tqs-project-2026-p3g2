CREATE TABLE identity_stay (
    id           uuid PRIMARY KEY,
    external_ref varchar(64) NOT NULL UNIQUE,
    check_in     timestamptz NOT NULL,
    check_out    timestamptz NOT NULL,
    CONSTRAINT identity_stay_check_out_not_before_check_in CHECK (check_out >= check_in)
);

CREATE TABLE identity_guest (
    id            uuid PRIMARY KEY,
    stay_id       uuid NOT NULL REFERENCES identity_stay (id),
    ref           varchar(64) NOT NULL,
    name          varchar(200) NOT NULL,
    birth_date    date NOT NULL,
    code_hash     varchar(64) NOT NULL UNIQUE,
    removed_at    timestamptz NULL,
    authorized_by uuid NULL REFERENCES identity_guest (id),
    authorized_at timestamptz NULL,
    UNIQUE (stay_id, ref)
);
