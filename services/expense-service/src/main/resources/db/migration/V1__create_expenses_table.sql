CREATE TABLE IF NOT EXISTS expenses (
    id UUID PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    category VARCHAR(100) NOT NULL,
    submitted_by VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reviewer_comment VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
