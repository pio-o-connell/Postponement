-- Postponement payment processing migration for MySQL.
-- Back up the database before running. Existing application records are preserved.

CREATE TABLE IF NOT EXISTS payments (
  Payment_ID BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  Application_ID BIGINT UNSIGNED NOT NULL,
  Application_Type VARCHAR(20) NOT NULL,
  Student_ID VARCHAR(10) NOT NULL,
  Amount_Minor BIGINT UNSIGNED NOT NULL,
  Currency VARCHAR(3) NOT NULL DEFAULT 'EUR',
  Payment_Status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  Stripe_Payment_Intent_ID VARCHAR(255) DEFAULT NULL,
  Created_At DATETIME NOT NULL,
  Paid_At DATETIME DEFAULT NULL,
  Updated_At DATETIME NOT NULL,
  PRIMARY KEY (Payment_ID),
  UNIQUE KEY uk_payment_application (Application_Type, Application_ID),
  UNIQUE KEY uk_payment_intent (Stripe_Payment_Intent_ID),
  KEY idx_payment_student (Student_ID),
  KEY idx_payment_status (Payment_Status),
  CONSTRAINT chk_payment_amount CHECK (Amount_Minor IN (5000, 10000)),
  CONSTRAINT chk_payment_currency CHECK (Currency = 'EUR')
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS payment_attempts (
  Attempt_ID BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  Payment_ID BIGINT UNSIGNED NOT NULL,
  Stripe_Session_ID VARCHAR(255) DEFAULT NULL,
  Stripe_Payment_Intent_ID VARCHAR(255) DEFAULT NULL,
  Attempt_Status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  Idempotency_Key VARCHAR(255) NOT NULL,
  Created_At DATETIME NOT NULL,
  Updated_At DATETIME NOT NULL,
  PRIMARY KEY (Attempt_ID),
  UNIQUE KEY uk_attempt_session (Stripe_Session_ID),
  UNIQUE KEY uk_attempt_idempotency (Idempotency_Key),
  KEY idx_attempt_payment (Payment_ID),
  CONSTRAINT fk_attempt_payment FOREIGN KEY (Payment_ID) REFERENCES payments(Payment_ID) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS refunds (
  Refund_ID BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  Payment_ID BIGINT UNSIGNED NOT NULL,
  Stripe_Refund_ID VARCHAR(255) DEFAULT NULL,
  Amount_Minor BIGINT UNSIGNED NOT NULL,
  Currency VARCHAR(3) NOT NULL DEFAULT 'EUR',
  Refund_Status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  Refund_Reason VARCHAR(500) DEFAULT NULL,
  Initiated_By BIGINT UNSIGNED NOT NULL,
  Created_At DATETIME NOT NULL,
  Completed_At DATETIME DEFAULT NULL,
  Updated_At DATETIME NOT NULL,
  PRIMARY KEY (Refund_ID),
  UNIQUE KEY uk_refund_stripe (Stripe_Refund_ID),
  KEY idx_refund_payment (Payment_ID),
  KEY idx_refund_status (Refund_Status),
  CONSTRAINT chk_refund_amount CHECK (Amount_Minor > 0),
  CONSTRAINT chk_refund_currency CHECK (Currency = 'EUR'),
  CONSTRAINT fk_refund_payment FOREIGN KEY (Payment_ID) REFERENCES payments(Payment_ID) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS stripe_webhook_events (
  Event_ID BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  Stripe_Event_ID VARCHAR(255) NOT NULL,
  Event_Type VARCHAR(150) NOT NULL,
  Processing_Status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
  Received_At DATETIME NOT NULL,
  Processed_At DATETIME DEFAULT NULL,
  Error_Message TEXT DEFAULT NULL,
  PRIMARY KEY (Event_ID),
  UNIQUE KEY uk_stripe_event (Stripe_Event_ID),
  KEY idx_webhook_status (Processing_Status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
