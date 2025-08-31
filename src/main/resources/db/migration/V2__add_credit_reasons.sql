-- Add new credit reason enum values
-- V2__add_credit_reasons.sql

ALTER TABLE user_credits_ledger 
DROP CONSTRAINT user_credits_ledger_reason_check;

ALTER TABLE user_credits_ledger 
ADD CONSTRAINT user_credits_ledger_reason_check 
CHECK (reason IN (
    'INITIAL_GRANT', 
    'PURCHASE', 
    'JOB_SUCCESS_DEBIT', 
    'JOB_SUCCESS',
    'REFUND', 
    'ADMIN_ADJUSTMENT',
    'SIGNUP_BONUS',
    'MANUAL_GRANT'
));
