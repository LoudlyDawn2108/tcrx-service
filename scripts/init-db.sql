-- Database initialization script for PostgreSQL
-- This script runs when the container starts for the first time

-- Create extensions if needed
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- The database and user are already created by environment variables
-- This script can contain any additional setup if needed

-- Grant all privileges to the application user
GRANT ALL PRIVILEGES ON DATABASE tcrx TO tcrx_user;
GRANT ALL PRIVILEGES ON SCHEMA public TO tcrx_user;
