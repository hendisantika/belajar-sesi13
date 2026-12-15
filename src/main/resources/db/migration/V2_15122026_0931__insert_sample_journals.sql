-- =====================================================================
-- Data contoh (sebelumnya dimuat @PostConstruct di memori). Dijalankan sekali oleh Flyway,
-- bukan setiap Pod start -> tidak terduplikasi walau ada banyak replika.
-- =====================================================================
INSERT INTO journal_entry (id, number, journal_date, description, total, posted_by)
VALUES (nextval('journal_entry_seq'), 'JV-20261201-0001', DATE '2026-12-01', 'Setoran modal awal', 50000000, 'flyway-seed'),
       (nextval('journal_entry_seq'), 'JV-20261205-0002', DATE '2026-12-05', 'Bayar sewa kantor Desember', 7500000, 'flyway-seed');

INSERT INTO journal_line (journal_id, line_no, account_code, debit, credit)
SELECT id, 1, '1101', 50000000, NULL FROM journal_entry WHERE number = 'JV-20261201-0001'
UNION ALL
SELECT id, 2, '3101', NULL, 50000000 FROM journal_entry WHERE number = 'JV-20261201-0001'
UNION ALL
SELECT id, 1, '5102', 7500000, NULL FROM journal_entry WHERE number = 'JV-20261205-0002'
UNION ALL
SELECT id, 2, '1101', NULL, 7500000 FROM journal_entry WHERE number = 'JV-20261205-0002';
