-- =====================================================================
-- Jurnal double entry. Data tinggal di PostgreSQL (PVC), bukan di Pod aplikasi
-- -> rolling update / rollback journal-service tidak mengubah data jurnal.
-- =====================================================================
CREATE SEQUENCE journal_entry_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE journal_entry
(
    id           BIGINT PRIMARY KEY DEFAULT nextval('journal_entry_seq'),
    number       VARCHAR(30)    NOT NULL,
    journal_date DATE           NOT NULL,
    description  VARCHAR(255)   NOT NULL,
    total        NUMERIC(19, 2) NOT NULL,
    posted_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    posted_by    VARCHAR(100)   NOT NULL,
    CONSTRAINT uk_journal_entry_number UNIQUE (number)
);

CREATE TABLE journal_line
(
    id           BIGSERIAL PRIMARY KEY,
    journal_id   BIGINT         NOT NULL REFERENCES journal_entry (id) ON DELETE CASCADE,
    line_no      INT            NOT NULL,
    account_code VARCHAR(20)    NOT NULL,
    debit        NUMERIC(19, 2),
    credit       NUMERIC(19, 2),
    -- tiap baris debit XOR kredit (> 0); aturan yang sama juga dicek di aplikasi
    CONSTRAINT ck_journal_line_amount CHECK (
        (COALESCE(debit, 0) > 0 AND COALESCE(credit, 0) = 0) OR
        (COALESCE(credit, 0) > 0 AND COALESCE(debit, 0) = 0))
);

CREATE INDEX idx_journal_line_journal ON journal_line (journal_id);
CREATE INDEX idx_journal_entry_date ON journal_entry (journal_date);
