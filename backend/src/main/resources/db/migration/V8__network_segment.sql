CREATE TABLE network_segment (
    from_code       VARCHAR(64) NOT NULL,
    to_code         VARCHAR(64) NOT NULL,
    distance_meters INTEGER     NOT NULL CHECK (distance_meters > 0),
    climb_meters    INTEGER     NOT NULL CHECK (climb_meters >= 0),
    descent_meters  INTEGER     NOT NULL CHECK (descent_meters >= 0),
    PRIMARY KEY (from_code, to_code),
    CHECK (from_code <> to_code)
);

CREATE UNIQUE INDEX network_segment_one_per_pair
    ON network_segment (LEAST(from_code, to_code), GREATEST(from_code, to_code));
