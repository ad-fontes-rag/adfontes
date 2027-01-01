CREATE TABLE documents (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE document_versions (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL REFERENCES documents (id),
    version_number INTEGER NOT NULL CHECK (version_number >= 1),
    original_filename TEXT NOT NULL CHECK (original_filename ~ '[^[:space:]]'),
    media_type TEXT NOT NULL CHECK (media_type ~ '[^[:space:]]'),
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0),
    sha256 TEXT NOT NULL CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Only version 1 may have no predecessor. Later versions must follow the same document.
    previous_version_number INTEGER GENERATED ALWAYS AS (
        CASE WHEN version_number > 1 THEN version_number - 1 END
    ) STORED,
    UNIQUE (document_id, version_number),
    UNIQUE (document_id, sha256),
    FOREIGN KEY (document_id, previous_version_number)
        REFERENCES document_versions (document_id, version_number)
);

GRANT SELECT, INSERT ON documents, document_versions TO adfontes_app;
