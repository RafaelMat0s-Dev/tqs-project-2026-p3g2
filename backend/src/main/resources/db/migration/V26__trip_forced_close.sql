-- US-E8-03: a viagem fechada à força pelo coordenador não tem hub de devolução.
ALTER TABLE trip_return ALTER COLUMN hub_code DROP NOT NULL;
