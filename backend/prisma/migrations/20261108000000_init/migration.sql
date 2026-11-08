-- CreateSchema
CREATE SCHEMA IF NOT EXISTS "public";

-- CreateEnum
CREATE TYPE "VehicleType" AS ENUM ('BIKE', 'TUK_TUK', 'ZIP', 'CAR', 'SEDAN', 'VAN_XL', 'COURIER');

-- CreateEnum
CREATE TYPE "Platform" AS ENUM ('PICKME', 'UBER');

-- CreateEnum
CREATE TYPE "ProfitabilityLevel" AS ENUM ('GREEN', 'AMBER', 'RED');

-- CreateEnum
CREATE TYPE "Role" AS ENUM ('DRIVER', 'ADMIN');

-- CreateTable
CREATE TABLE "drivers" (
    "id" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "api_key_hash" TEXT NOT NULL,
    "role" "Role" NOT NULL DEFAULT 'DRIVER',
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "drivers_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "vehicle_rates" (
    "vehicle_type" "VehicleType" NOT NULL,
    "display_name" TEXT NOT NULL,
    "pickme_commission_rate" DECIMAL(5,4) NOT NULL,
    "uber_commission_rate" DECIMAL(5,4) NOT NULL,
    "running_cost_per_km" DECIMAL(10,2) NOT NULL,
    "min_profitable_rate_per_km" DECIMAL(10,2) NOT NULL,
    "updated_at" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "vehicle_rates_pkey" PRIMARY KEY ("vehicle_type")
);

-- CreateTable
CREATE TABLE "trips" (
    "id" TEXT NOT NULL,
    "driver_id" TEXT NOT NULL,
    "client_trip_id" TEXT NOT NULL,
    "platform" "Platform" NOT NULL,
    "vehicle_type" "VehicleType" NOT NULL,
    "fare" DECIMAL(10,2) NOT NULL,
    "distance_km" DECIMAL(8,2) NOT NULL,
    "gross_rate_per_km" DECIMAL(10,2) NOT NULL,
    "net_profit_per_km" DECIMAL(10,2) NOT NULL,
    "profitability_level" "ProfitabilityLevel" NOT NULL,
    "captured_at" TIMESTAMP(3) NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "trips_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "drivers_api_key_hash_key" ON "drivers"("api_key_hash");

-- CreateIndex
CREATE INDEX "trips_driver_id_captured_at_idx" ON "trips"("driver_id", "captured_at");

-- CreateIndex
CREATE INDEX "trips_captured_at_idx" ON "trips"("captured_at");

-- CreateIndex
CREATE UNIQUE INDEX "trips_driver_id_client_trip_id_key" ON "trips"("driver_id", "client_trip_id");

-- AddForeignKey
ALTER TABLE "trips" ADD CONSTRAINT "trips_driver_id_fkey" FOREIGN KEY ("driver_id") REFERENCES "drivers"("id") ON DELETE CASCADE ON UPDATE CASCADE;

