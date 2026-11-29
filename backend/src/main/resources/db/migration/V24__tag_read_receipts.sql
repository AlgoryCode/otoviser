-- Okundu bilgisi: when off, neither side sees the other's "seen" (like WhatsApp).
ALTER TABLE customer_vehicles ADD COLUMN read_receipts BOOLEAN DEFAULT TRUE NOT NULL;
