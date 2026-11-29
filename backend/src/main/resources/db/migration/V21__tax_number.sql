-- OtoViser: the "Onaylı işletme" application can be made with the tax number (VKN, or TCKN for a sole trader) and tax
-- office instead of, or besides, a photo of the tax certificate.
ALTER TABLE businesses ADD COLUMN tax_number VARCHAR(11);
ALTER TABLE businesses ADD COLUMN tax_office VARCHAR(80);
