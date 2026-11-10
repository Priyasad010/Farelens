-- CreateEnum
CREATE TYPE "BillingPlan" AS ENUM ('MONTHLY', 'YEARLY');

-- AlterTable: existing drivers also get a 14-day trial, counted from this migration.
ALTER TABLE "drivers" ADD COLUMN     "pro_expires_at" TIMESTAMP(3),
ADD COLUMN     "trial_ends_at" TIMESTAMP(3) NOT NULL DEFAULT (now() + interval '14 days');

-- CreateTable
CREATE TABLE "payments" (
    "id" TEXT NOT NULL,
    "driver_id" TEXT NOT NULL,
    "plan" "BillingPlan" NOT NULL,
    "amount_lkr" INTEGER NOT NULL,
    "days_granted" INTEGER NOT NULL,
    "expires_from" TIMESTAMP(3),
    "expires_to" TIMESTAMP(3) NOT NULL,
    "note" TEXT,
    "request_id" TEXT,
    "granted_by_id" TEXT NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "payments_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "payments_request_id_key" ON "payments"("request_id");

-- CreateIndex
CREATE INDEX "payments_driver_id_created_at_idx" ON "payments"("driver_id", "created_at");

-- CreateIndex
CREATE INDEX "payments_created_at_idx" ON "payments"("created_at");

-- AddForeignKey
ALTER TABLE "payments" ADD CONSTRAINT "payments_driver_id_fkey" FOREIGN KEY ("driver_id") REFERENCES "drivers"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
