CREATE TABLE quotes (
    id UUID PRIMARY KEY,

    property_value NUMERIC(15, 2) NOT NULL,
    year_built INTEGER NOT NULL,
    square_footage INTEGER NOT NULL,
    zip_code VARCHAR(5) NOT NULL,
    construction_type VARCHAR(20) NOT NULL,
    roof_age INTEGER NOT NULL,
    previous_claims INTEGER NOT NULL,

    coverage_amount NUMERIC(15, 2) NOT NULL,
    deductible NUMERIC(15, 2) NOT NULL,

    base_premium NUMERIC(15, 2),
    risk_multiplier NUMERIC,
    annual_premium NUMERIC(21, 2),

    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',

    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_property_value
        CHECK (property_value > 0 AND property_value <> 'NaN'),

    CONSTRAINT chk_year_built
        CHECK (year_built BETWEEN 1 AND
            EXTRACT(YEAR FROM created_at AT TIME ZONE 'UTC')),

    CONSTRAINT chk_square_footage
        CHECK (square_footage > 0),

    CONSTRAINT chk_zip_code
        CHECK (zip_code ~ '^[0-9]{5}$'),

    CONSTRAINT chk_construction_type
        CHECK (construction_type IN (
            'WOOD', 'BRICK', 'CONCRETE', 'STEEL', 'MASONRY'
        )),

    CONSTRAINT chk_roof_age
        CHECK (roof_age BETWEEN 0 AND
            EXTRACT(YEAR FROM created_at AT TIME ZONE 'UTC') - year_built),

    CONSTRAINT chk_previous_claims
        CHECK (previous_claims BETWEEN 0 AND 100),

    CONSTRAINT chk_coverage_amount
        CHECK (coverage_amount > 0 AND coverage_amount <> 'NaN'),

    CONSTRAINT chk_deductible
        CHECK (deductible >= 0 AND deductible < coverage_amount),

    CONSTRAINT chk_base_premium
        CHECK (base_premium > 0 AND base_premium <> 'NaN'),

    CONSTRAINT chk_risk_multiplier
        CHECK (risk_multiplier > 0 AND risk_multiplier < 'Infinity'),

    CONSTRAINT chk_annual_premium
        CHECK (annual_premium > 0 AND annual_premium <> 'NaN'),

    CONSTRAINT chk_quote_status
        CHECK (status IN (
            'DRAFT', 'GENERATED', 'ACCEPTED', 'REJECTED'
        )),

    CONSTRAINT chk_expiration
        CHECK (expires_at > created_at),

    CONSTRAINT chk_version
        CHECK (version >= 0),

    CONSTRAINT chk_premium_consistency
        CHECK (
            (
                status = 'DRAFT'
                AND base_premium IS NULL
                AND risk_multiplier IS NULL
                AND annual_premium IS NULL
            )
            OR
            (
                status <> 'DRAFT'
                AND base_premium IS NOT NULL
                AND risk_multiplier IS NOT NULL
                AND annual_premium IS NOT NULL
            )
        )
);

CREATE INDEX idx_quotes_status_created_at
    ON quotes (status, created_at DESC);

CREATE INDEX idx_quotes_active_expiration
    ON quotes (expires_at)
    WHERE status IN ('DRAFT', 'GENERATED');