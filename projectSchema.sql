-- ============================================================
--  HomeHelper – Intelligent Residence Allocation & Fiscal Engine
--  Database: semester_project
--  MySQL Schema Script
--  Author: Muhammad Musa
-- ============================================================

USE semester_project;

-- ============================================================
-- TABLE 1: Resident
-- ============================================================
CREATE TABLE IF NOT EXISTS Resident (
    residentId      VARCHAR(20)     NOT NULL,
    name            VARCHAR(100)    NOT NULL,
    email           VARCHAR(150)    NOT NULL,
    gender          VARCHAR(10)     NOT NULL,
    status          VARCHAR(20)     NOT NULL DEFAULT 'Pending',
    enrollmentDate  DATE            NOT NULL,

    CONSTRAINT pk_Resident          PRIMARY KEY (residentId),
    CONSTRAINT uq_Resident_email    UNIQUE (email),

    CONSTRAINT chk_Resident_status  CHECK (status IN ('Pending','Verified','Flagged','Suspended','CheckedOut')),
    CONSTRAINT chk_Resident_gender  CHECK (gender IN ('Male','Female','Other'))
);

-- ============================================================
-- TABLE 2: PreferenceProfile
-- ============================================================
CREATE TABLE IF NOT EXISTS PreferenceProfile (
    profileId           VARCHAR(20)     NOT NULL,
    residentId          VARCHAR(20)     NOT NULL,
    sleepSchedule       VARCHAR(20)     NOT NULL,
    studyHabits         VARCHAR(20)     NOT NULL,
    cleanlinessLevel    INT             NOT NULL DEFAULT 3,
    roomTypePreference  VARCHAR(20)     NOT NULL,
    acPreference        TINYINT(1)      NOT NULL DEFAULT 0,
    foodPreference      TINYINT(1)      NOT NULL DEFAULT 0,
    personalityType     VARCHAR(20)     NOT NULL DEFAULT 'Ambivert',
    lastUpdated         DATE            NOT NULL,

    CONSTRAINT pk_PreferenceProfile         PRIMARY KEY (profileId),
    CONSTRAINT fk_PrefProfile_Resident      FOREIGN KEY (residentId)
                                            REFERENCES Resident(residentId)
                                            ON DELETE CASCADE
                                            ON UPDATE CASCADE,
    CONSTRAINT uq_PrefProfile_Resident      UNIQUE (residentId),
    CONSTRAINT chk_PrefProfile_clean        CHECK (cleanlinessLevel BETWEEN 1 AND 5),
    CONSTRAINT chk_PrefProfile_personality  CHECK (personalityType IN ('Introvert','Extrovert','Ambivert'))
);

-- ============================================================
-- TABLE 3: Room
-- roomNumber is only unique within a floor, not globally
-- ============================================================
CREATE TABLE IF NOT EXISTS Room (
    roomId              VARCHAR(20)     NOT NULL,
    roomNumber          VARCHAR(10)     NOT NULL,
    floor               INT             NOT NULL,
    type                VARCHAR(20)     NOT NULL,
    hasAC               TINYINT(1)      NOT NULL DEFAULT 0,
    hasFood             TINYINT(1)      NOT NULL DEFAULT 0,
    maxCapacity         INT             NOT NULL,
    currentOccupancy    INT             NOT NULL DEFAULT 0,
    basePrice           DOUBLE          NOT NULL DEFAULT 0.0,
    acSurcharge         DOUBLE          NOT NULL DEFAULT 2000.0,
    foodSurcharge       DOUBLE          NOT NULL DEFAULT 3500.0,
    status              VARCHAR(20)     NOT NULL DEFAULT 'Available',

    CONSTRAINT pk_Room                     PRIMARY KEY (roomId),
    CONSTRAINT uq_Room_floor_roomNumber   UNIQUE (floor, roomNumber),
    CONSTRAINT chk_Room_status            CHECK (status IN ('Available','Occupied','Maintenance','Restricted')),
    CONSTRAINT chk_Room_type              CHECK (type IN ('Single','Double','Triple')),
    CONSTRAINT chk_Room_occupancy         CHECK (currentOccupancy >= 0),
    CONSTRAINT chk_Room_capacity          CHECK (maxCapacity > 0),
    CONSTRAINT chk_Room_occ_le_cap        CHECK (currentOccupancy <= maxCapacity),
    CONSTRAINT chk_Room_type_capacity     CHECK (
        (type = 'Single' AND maxCapacity = 1) OR
        (type = 'Double' AND maxCapacity = 2) OR
        (type = 'Triple' AND maxCapacity = 3)
    ),
    CONSTRAINT chk_Room_basePrice         CHECK (basePrice >= 0.0),
    CONSTRAINT chk_Room_acSurcharge       CHECK (acSurcharge >= 0.0),
    CONSTRAINT chk_Room_foodSurcharge     CHECK (foodSurcharge >= 0.0)
);

-- ============================================================
-- TABLE 4: RoomAllocation
-- ============================================================
CREATE TABLE IF NOT EXISTS RoomAllocation (
    allocationId        VARCHAR(20)     NOT NULL,
    residentId          VARCHAR(20)     NOT NULL,
    roomId              VARCHAR(20)     NOT NULL,
    startDate           DATE            NOT NULL,
    endDate             DATE            NULL,
    compatibilityScore  DOUBLE          NOT NULL DEFAULT 0.0,
    status              VARCHAR(20)     NOT NULL DEFAULT 'Active',

    CONSTRAINT pk_RoomAllocation            PRIMARY KEY (allocationId),
    CONSTRAINT fk_RoomAlloc_Resident        FOREIGN KEY (residentId)
                                            REFERENCES Resident(residentId)
                                            ON DELETE CASCADE
                                            ON UPDATE CASCADE,
    CONSTRAINT fk_RoomAlloc_Room            FOREIGN KEY (roomId)
                                            REFERENCES Room(roomId)
                                            ON DELETE RESTRICT
                                            ON UPDATE CASCADE,
    CONSTRAINT chk_RoomAlloc_status         CHECK (status IN ('Active','Transferred','Ended','Waitlisted')),
    CONSTRAINT chk_RoomAlloc_dates          CHECK (endDate IS NULL OR endDate >= startDate),
    CONSTRAINT chk_RoomAlloc_score          CHECK (compatibilityScore >= 0.0),

    INDEX idx_RoomAlloc_resident (residentId),
    INDEX idx_RoomAlloc_room     (roomId),
    INDEX idx_RoomAlloc_status   (status)
);

-- ============================================================
-- TABLE 5: FeeLedger
-- ============================================================
CREATE TABLE IF NOT EXISTS FeeLedger (
    ledgerId        VARCHAR(20)     NOT NULL,
    residentId      VARCHAR(20)     NOT NULL,
    billingPeriod   VARCHAR(20)     NOT NULL,
    generatedDate   DATE            NOT NULL,
    totalAmount     DOUBLE          NOT NULL DEFAULT 0.0,
    status          VARCHAR(20)     NOT NULL DEFAULT 'Unpaid',

    CONSTRAINT pk_FeeLedger                 PRIMARY KEY (ledgerId),
    CONSTRAINT fk_FeeLedger_Resident        FOREIGN KEY (residentId)
                                            REFERENCES Resident(residentId)
                                            ON DELETE CASCADE
                                            ON UPDATE CASCADE,
    CONSTRAINT uq_FeeLedger_period          UNIQUE (residentId, billingPeriod),
    CONSTRAINT chk_FeeLedger_status         CHECK (status IN ('Unpaid','Paid','Partial','Flagged')),
    CONSTRAINT chk_FeeLedger_amount         CHECK (totalAmount >= 0.0),

    INDEX idx_FeeLedger_resident (residentId),
    INDEX idx_FeeLedger_status   (status)
);

-- ============================================================
-- TABLE 6: FeeLineItem
-- ============================================================
CREATE TABLE IF NOT EXISTS FeeLineItem (
    lineItemId      VARCHAR(20)     NOT NULL,
    ledgerId        VARCHAR(20)     NOT NULL,
    description     VARCHAR(200)    NOT NULL,
    amount          DOUBLE          NOT NULL,
    createdDate     DATE            NOT NULL,

    CONSTRAINT pk_FeeLineItem               PRIMARY KEY (lineItemId),
    CONSTRAINT fk_FeeLineItem_Ledger        FOREIGN KEY (ledgerId)
                                            REFERENCES FeeLedger(ledgerId)
                                            ON DELETE CASCADE
                                            ON UPDATE CASCADE,

    INDEX idx_FeeLineItem_ledger (ledgerId)
);

-- ============================================================
-- TABLE 7: FeeAdjustment
-- ============================================================
CREATE TABLE IF NOT EXISTS FeeAdjustment (
    adjustmentId    VARCHAR(20)     NOT NULL,
    ledgerId        VARCHAR(20)     NOT NULL,
    adjustmentType  VARCHAR(20)     NOT NULL,
    reason          VARCHAR(200)    NOT NULL,
    amount          DOUBLE          NOT NULL,
    appliedDate     DATE            NOT NULL,
    appliedBy       VARCHAR(20)     NOT NULL,

    CONSTRAINT pk_FeeAdjustment             PRIMARY KEY (adjustmentId),
    CONSTRAINT fk_FeeAdjustment_Ledger      FOREIGN KEY (ledgerId)
                                            REFERENCES FeeLedger(ledgerId)
                                            ON DELETE CASCADE
                                            ON UPDATE CASCADE,
    CONSTRAINT chk_FeeAdj_type              CHECK (adjustmentType IN ('Discount','Penalty','Scholarship')),

    INDEX idx_FeeAdjustment_ledger (ledgerId)
);

-- ============================================================
-- TABLE 8: Payment
-- ============================================================
CREATE TABLE IF NOT EXISTS Payment (
    paymentId       VARCHAR(20)     NOT NULL,
    ledgerId        VARCHAR(20)     NOT NULL,
    amount          DOUBLE          NOT NULL,
    paymentDate     DATE            NOT NULL,
    method          VARCHAR(30)     NOT NULL,
    referenceNumber VARCHAR(50)     NOT NULL,

    CONSTRAINT pk_Payment                   PRIMARY KEY (paymentId),
    CONSTRAINT fk_Payment_Ledger            FOREIGN KEY (ledgerId)
                                            REFERENCES FeeLedger(ledgerId)
                                            ON DELETE RESTRICT
                                            ON UPDATE CASCADE,
    CONSTRAINT uq_Payment_reference         UNIQUE (referenceNumber),
    CONSTRAINT chk_Payment_method           CHECK (method IN ('Cash','BankTransfer','Online')),
    CONSTRAINT chk_Payment_amount           CHECK (amount > 0.0),

    INDEX idx_Payment_ledger (ledgerId)
);

-- ============================================================
-- TABLE 9: AuditLog
-- ============================================================
CREATE TABLE IF NOT EXISTS AuditLog (
    logId           BIGINT          NOT NULL AUTO_INCREMENT,
    eventType       VARCHAR(50)     NOT NULL,
    entityType      VARCHAR(30)     NOT NULL,
    entityId        VARCHAR(20)     NOT NULL,
    performedBy     VARCHAR(20)     NOT NULL,
    eventTimestamp  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    details         TEXT            NULL,

    CONSTRAINT pk_AuditLog PRIMARY KEY (logId),

    INDEX idx_AuditLog_entity    (entityType, entityId),
    INDEX idx_AuditLog_timestamp (eventTimestamp),
    INDEX idx_AuditLog_eventType (eventType)
);

-- ============================================================
-- TABLE 10: SimulationSession
-- ============================================================
CREATE TABLE IF NOT EXISTS SimulationSession (
    sessionId       VARCHAR(20)     NOT NULL,
    createdBy       VARCHAR(20)     NOT NULL,
    createdAt       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    parameters      TEXT            NOT NULL,
    scope           VARCHAR(100)    NOT NULL,
    resultSummary   TEXT            NULL,
    status          VARCHAR(20)     NOT NULL DEFAULT 'Draft',

    CONSTRAINT pk_SimulationSession   PRIMARY KEY (sessionId),
    CONSTRAINT chk_SimSession_status  CHECK (status IN ('Draft','Completed','Discarded')),

    INDEX idx_SimSession_createdAt (createdAt)
);

-- ============================================================
-- OPTIONAL PATCHES FOR OLDER DATABASES
-- Run these only if you are upgrading an existing DB
-- ============================================================

-- Add personalityType if missing
-- ALTER TABLE PreferenceProfile
-- ADD COLUMN personalityType VARCHAR(20) NOT NULL DEFAULT 'Ambivert' AFTER foodPreference;

-- Add custom room pricing if missing
-- ALTER TABLE Room
-- ADD COLUMN basePrice DOUBLE NOT NULL DEFAULT 0.0 AFTER currentOccupancy,
-- ADD COLUMN acSurcharge DOUBLE NOT NULL DEFAULT 2000.0 AFTER basePrice,
-- ADD COLUMN foodSurcharge DOUBLE NOT NULL DEFAULT 3500.0 AFTER acSurcharge;

-- Replace global roomNumber uniqueness with floor + roomNumber uniqueness
-- ALTER TABLE Room DROP INDEX uq_Room_roomNumber;
-- ALTER TABLE Room ADD CONSTRAINT uq_Room_floor_roomNumber UNIQUE (floor, roomNumber);

-- ============================================================
-- VIEWS
-- ============================================================

CREATE OR REPLACE VIEW vw_ActiveAllocations AS
SELECT
    ra.allocationId,
    r.residentId,
    r.name              AS residentName,
    r.gender,
    rm.roomId,
    rm.roomNumber,
    rm.floor,
    rm.type             AS roomType,
    rm.hasAC,
    rm.hasFood,
    rm.basePrice,
    rm.acSurcharge,
    rm.foodSurcharge,
    ra.startDate,
    ra.compatibilityScore
FROM RoomAllocation ra
JOIN Resident r  ON ra.residentId = r.residentId
JOIN Room     rm ON ra.roomId     = rm.roomId
WHERE ra.status = 'Active';

CREATE OR REPLACE VIEW vw_OutstandingBalances AS
SELECT
    r.residentId,
    r.name,
    fl.ledgerId,
    fl.billingPeriod,
    fl.totalAmount,
    COALESCE(SUM(p.amount), 0)                  AS totalPaid,
    fl.totalAmount - COALESCE(SUM(p.amount), 0) AS balance,
    fl.status
FROM FeeLedger fl
JOIN Resident r  ON fl.residentId = r.residentId
LEFT JOIN Payment p ON fl.ledgerId = p.ledgerId
WHERE fl.status IN ('Unpaid','Partial')
GROUP BY
    r.residentId,
    r.name,
    fl.ledgerId,
    fl.billingPeriod,
    fl.totalAmount,
    fl.status;

-- ============================================================
-- END OF SCHEMA
-- ============================================================
