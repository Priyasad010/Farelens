-- CreateTable
CREATE TABLE "fuel_price_revisions" (
    "id" TEXT NOT NULL,
    "effective_from" TIMESTAMP(3) NOT NULL,
    "petrol_92" DECIMAL(10,2) NOT NULL,
    "petrol_95" DECIMAL(10,2) NOT NULL,
    "auto_diesel" DECIMAL(10,2) NOT NULL,
    "super_diesel" DECIMAL(10,2) NOT NULL,
    "source" TEXT NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "fuel_price_revisions_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE INDEX "fuel_price_revisions_effective_from_created_at_idx" ON "fuel_price_revisions"("effective_from", "created_at");

