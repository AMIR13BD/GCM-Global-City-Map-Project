-- Payment card captured at signup (prototype only — not PCI-safe for production).
USE gcm_proto;

ALTER TABLE customer ADD COLUMN card_number VARCHAR(19) NOT NULL DEFAULT '';
ALTER TABLE customer ADD COLUMN card_expiry VARCHAR(7) NOT NULL DEFAULT '';
ALTER TABLE customer ADD COLUMN card_cvv VARCHAR(3) NOT NULL DEFAULT '';
