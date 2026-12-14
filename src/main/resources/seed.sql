INSERT INTO clients (name, company, email, phone) VALUES
('Arun Kumar', 'Arun Publishers', 'arun@publishers.com', '9876543210'),
('Meera Iyer', 'GreenLeaf Legal', 'meera@greenleaf.in', '9123456780'),
('Sanjay Patel', 'Nova Tech Solutions', 'sanjay@novatech.io', '9988776655'),
('Dr. Priya', 'City Hospital', 'admin@cityhospital.org', '9001122334');

INSERT INTO translators (name, email, phone, languages, rate_per_word) VALUES
('Divya R', 'divya@lang.com', '9811111111', 'English -> Tamil', 1.20),
('Karthik S', 'karthik@lang.com', '9822222222', 'English -> Hindi', 1.00),
('Fathima N', 'fathima@lang.com', '9833333333', 'Tamil -> English', 1.30),
('Joseph M', 'joseph@lang.com', '9844444444', 'English -> Malayalam', 1.10),
('Anita Rao', 'anita@lang.com', '9855555555', 'Hindi -> English', 1.15);

INSERT INTO jobs (client_id, translator_id, title, source_lang, target_lang, word_count, rate_per_word, amount, status, due_date, notes) VALUES
(1, 1, 'Children''s Story Book', 'English', 'Tamil', 4500, 1.20, 5400.00, 'DELIVERED', '2026-04-20', 'Keep simple language for kids.'),
(2, 3, 'Court Affidavit', 'Tamil', 'English', 1200, 1.30, 1560.00, 'COMPLETED', '2026-05-02', 'Certified translation needed.'),
(3, 2, 'Product User Manual', 'English', 'Hindi', 8000, 1.00, 8000.00, 'IN_PROGRESS', '2026-06-10', 'Technical terms glossary provided.'),
(4, 1, 'Patient Consent Forms', 'English', 'Tamil', 2000, 1.20, 2400.00, 'PENDING', '2026-06-18', '5 forms, same template.'),
(1, 5, 'Author Bio & Blurb', 'Hindi', 'English', 600, 1.15, 690.00, 'DELIVERED', '2026-04-28', ''),
(3, 4, 'Mobile App UI Strings', 'English', 'Malayalam', 1500, 1.10, 1650.00, 'PENDING', '2026-06-25', 'JSON file, keep placeholders.');
