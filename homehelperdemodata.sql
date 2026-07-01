-- ============================================================
--  HomeHelper – Demo Dataset
--  Purpose : Live class demonstration
--  Run on  : semester_project (after schema script)
--  Safe to re-run: YES — uses INSERT IGNORE throughout
-- ============================================================

USE semester_project;

-- ============================================================
-- SECTION 1 : ROOMS  (12 rooms, 3 floors, mixed types)
-- Story: Floor 1 = Singles, Floor 2 = Doubles, Floor 3 = Triples
--        Some AC, some food, one in Maintenance
-- ============================================================

INSERT IGNORE INTO Room
    (roomId, roomNumber, floor, type, hasAC, hasFood, maxCapacity, currentOccupancy, basePrice, acSurcharge, foodSurcharge, status)
VALUES
-- Floor 1 – Singles
('RM-101', '101', 1, 'Single', 0, 0, 1, 0, 15000.0, 2000.0, 3500.0, 'Available'),
('RM-102', '102', 1, 'Single', 1, 0, 1, 1, 15000.0, 2000.0, 3500.0, 'Occupied'),
('RM-103', '103', 1, 'Single', 0, 1, 1, 1, 15000.0, 2000.0, 3500.0, 'Occupied'),
('RM-104', '104', 1, 'Single', 1, 1, 1, 0, 15000.0, 2000.0, 3500.0, 'Maintenance'),

-- Floor 2 – Doubles
('RM-201', '201', 2, 'Double', 0, 0, 2, 1, 12000.0, 2000.0, 3500.0, 'Available'),
('RM-202', '202', 2, 'Double', 1, 0, 2, 2, 12000.0, 2000.0, 3500.0, 'Occupied'),
('RM-203', '203', 2, 'Double', 0, 1, 2, 0, 12000.0, 2000.0, 3500.0, 'Available'),
('RM-204', '204', 2, 'Double', 1, 1, 2, 1, 12000.0, 2000.0, 3500.0, 'Available'),

-- Floor 3 – Triples
('RM-301', '301', 3, 'Triple', 0, 0, 3, 3, 9000.0,  2000.0, 3500.0, 'Occupied'),
('RM-302', '302', 3, 'Triple', 1, 0, 3, 2, 9000.0,  2000.0, 3500.0, 'Available'),
('RM-303', '303', 3, 'Triple', 0, 1, 3, 1, 9000.0,  2000.0, 3500.0, 'Available'),
('RM-304', '304', 3, 'Triple', 1, 1, 3, 0, 9000.0,  2000.0, 3500.0, 'Available');

-- ============================================================
-- SECTION 2 : RESIDENTS  (10 residents, varied statuses)
-- Story shows: verified active students, a pending newcomer,
--              a flagged case, and a checked-out alumnus
-- ============================================================

INSERT IGNORE INTO Resident
    (residentId, name, email, gender, status, enrollmentDate)
VALUES
('RS-001', 'Ali Hassan',       'ali.hassan@uni.edu',     'Male',   'Verified',   '2024-09-01'),
('RS-002', 'Sara Khan',        'sara.khan@uni.edu',      'Female', 'Verified',   '2024-09-01'),
('RS-003', 'Bilal Ahmed',      'bilal.ahmed@uni.edu',    'Male',   'Verified',   '2024-09-01'),
('RS-004', 'Ayesha Malik',     'ayesha.malik@uni.edu',   'Female', 'Verified',   '2024-09-01'),
('RS-005', 'Omar Farooq',      'omar.farooq@uni.edu',    'Male',   'Verified',   '2024-09-01'),
('RS-006', 'Hina Raza',        'hina.raza@uni.edu',      'Female', 'Verified',   '2024-09-01'),
('RS-007', 'Usman Tariq',      'usman.tariq@uni.edu',    'Male',   'Verified',   '2024-09-01'),
('RS-008', 'Zara Siddiqui',    'zara.siddiqui@uni.edu',  'Female', 'Verified',   '2024-09-01'),
('RS-009', 'Kamran Javed',     'kamran.javed@uni.edu',   'Male',   'Flagged',    '2024-09-01'),  -- flagged: overdue fees
('RS-010', 'Nadia Sheikh',     'nadia.sheikh@uni.edu',   'Female', 'Pending',    '2025-02-01');  -- new applicant

-- ============================================================
-- SECTION 3 : PREFERENCE PROFILES
-- ============================================================

INSERT IGNORE INTO PreferenceProfile
    (profileId, residentId, sleepSchedule, studyHabits, cleanlinessLevel, roomTypePreference, acPreference, foodPreference, personalityType, lastUpdated)
VALUES
('PP-001', 'RS-001', 'EarlyBird',  'Morning',   4, 'Single', 1, 0, 'Introvert',  '2024-09-05'),
('PP-002', 'RS-002', 'EarlyBird',  'Morning',   5, 'Single', 0, 1, 'Introvert',  '2024-09-05'),
('PP-003', 'RS-003', 'NightOwl',   'Night',     3, 'Double', 0, 0, 'Extrovert',  '2024-09-05'),
('PP-004', 'RS-004', 'NightOwl',   'Night',     3, 'Double', 1, 1, 'Extrovert',  '2024-09-05'),
('PP-005', 'RS-005', 'Flexible',   'Afternoon', 4, 'Double', 1, 0, 'Ambivert',   '2024-09-05'),
('PP-006', 'RS-006', 'EarlyBird',  'Morning',   5, 'Double', 1, 1, 'Introvert',  '2024-09-05'),
('PP-007', 'RS-007', 'NightOwl',   'Night',     2, 'Triple', 0, 0, 'Extrovert',  '2024-09-05'),
('PP-008', 'RS-008', 'Flexible',   'Afternoon', 4, 'Triple', 1, 1, 'Ambivert',   '2024-09-05'),
('PP-009', 'RS-009', 'NightOwl',   'Night',     2, 'Triple', 0, 0, 'Extrovert',  '2024-09-05'),
('PP-010', 'RS-010', 'EarlyBird',  'Morning',   5, 'Single', 1, 1, 'Introvert',  '2025-02-03');

-- ============================================================
-- SECTION 4 : ROOM ALLOCATIONS
-- 8 active allocations; 1 transferred (room change demo);
-- RS-010 is Pending (not yet allocated)
-- ============================================================

INSERT IGNORE INTO RoomAllocation
    (allocationId, residentId, roomId, startDate, endDate, compatibilityScore, status)
VALUES
-- Active allocations
('AL-001', 'RS-001', 'RM-102', '2024-09-10', NULL, 91.5,  'Active'),   -- Single AC
('AL-002', 'RS-002', 'RM-103', '2024-09-10', NULL, 88.0,  'Active'),   -- Single Food
('AL-003', 'RS-003', 'RM-201', '2024-09-10', NULL, 76.0,  'Active'),   -- Double (1 of 2)
('AL-004', 'RS-005', 'RM-202', '2024-09-10', NULL, 82.5,  'Active'),   -- Double AC full
('AL-005', 'RS-006', 'RM-202', '2024-09-10', NULL, 79.0,  'Active'),   -- Double AC full (roommate)
('AL-006', 'RS-007', 'RM-301', '2024-09-10', NULL, 68.0,  'Active'),   -- Triple full
('AL-007', 'RS-008', 'RM-301', '2024-09-10', NULL, 72.5,  'Active'),   -- Triple full
('AL-008', 'RS-009', 'RM-301', '2024-09-10', NULL, 65.0,  'Active'),   -- Triple full (flagged resident)

-- RS-004 transferred from RM-204 to RM-302 (demonstrates transfer history)
('AL-009', 'RS-004', 'RM-204', '2024-09-10', '2024-11-01', 55.0, 'Transferred'),
('AL-010', 'RS-004', 'RM-302', '2024-11-02', NULL,          84.0, 'Active');

-- ============================================================
-- SECTION 5 : FEE LEDGERS  (billingPeriod = "MMM-YYYY")
-- Two billing periods: Sep-2024 (settled) and Feb-2025 (in progress)
-- ============================================================

INSERT IGNORE INTO FeeLedger
    (ledgerId, residentId, billingPeriod, generatedDate, totalAmount, status)
VALUES
-- Sep-2024 bills  (most paid, one partial, one flagged)
('FL-001', 'RS-001', 'Sep-2024', '2024-09-15', 17000.0, 'Paid'),       -- Single + AC
('FL-002', 'RS-002', 'Sep-2024', '2024-09-15', 18500.0, 'Paid'),       -- Single + Food
('FL-003', 'RS-003', 'Sep-2024', '2024-09-15', 12000.0, 'Paid'),       -- Double plain
('FL-004', 'RS-004', 'Sep-2024', '2024-09-15', 12000.0, 'Paid'),       -- Double plain (pre-transfer)
('FL-005', 'RS-005', 'Sep-2024', '2024-09-15', 14000.0, 'Paid'),       -- Double + AC
('FL-006', 'RS-006', 'Sep-2024', '2024-09-15', 14000.0, 'Paid'),       -- Double + AC
('FL-007', 'RS-007', 'Sep-2024', '2024-09-15',  9000.0, 'Paid'),       -- Triple plain
('FL-008', 'RS-008', 'Sep-2024', '2024-09-15',  9000.0, 'Partial'),    -- Triple (partial payment demo)
('FL-009', 'RS-009', 'Sep-2024', '2024-09-15',  9000.0, 'Flagged'),    -- Triple (non-payment → flagged)

-- Feb-2025 bills  (current period — unpaid/partial for live demo)
('FL-010', 'RS-001', 'Feb-2025', '2025-02-15', 17000.0, 'Paid'),
('FL-011', 'RS-002', 'Feb-2025', '2025-02-15', 18500.0, 'Unpaid'),     -- overdue demo
('FL-012', 'RS-003', 'Feb-2025', '2025-02-15', 12000.0, 'Partial'),
('FL-013', 'RS-004', 'Feb-2025', '2025-02-15', 11000.0, 'Unpaid'),     -- Triple after transfer
('FL-014', 'RS-005', 'Feb-2025', '2025-02-15', 14000.0, 'Paid'),
('FL-015', 'RS-006', 'Feb-2025', '2025-02-15', 17500.0, 'Unpaid'),     -- scholarship applied below
('FL-016', 'RS-009', 'Feb-2025', '2025-02-15',  9000.0, 'Flagged');    -- repeat offender

-- ============================================================
-- SECTION 6 : FEE LINE ITEMS
-- Breakdown of charges per ledger (shown in Fees screen)
-- ============================================================

INSERT IGNORE INTO FeeLineItem
    (lineItemId, ledgerId, description, amount, createdDate)
VALUES
-- FL-001: Ali Sep-2024 (Single + AC)
('LI-001', 'FL-001', 'Base Room Rent – Single',     15000.0, '2024-09-15'),
('LI-002', 'FL-001', 'AC Surcharge',                 2000.0, '2024-09-15'),

-- FL-002: Sara Sep-2024 (Single + Food)
('LI-003', 'FL-002', 'Base Room Rent – Single',     15000.0, '2024-09-15'),
('LI-004', 'FL-002', 'Food Plan Surcharge',          3500.0, '2024-09-15'),

-- FL-005: Omar Sep-2024 (Double + AC)
('LI-005', 'FL-005', 'Base Room Rent – Double',     12000.0, '2024-09-15'),
('LI-006', 'FL-005', 'AC Surcharge',                 2000.0, '2024-09-15'),

-- FL-009: Kamran Sep-2024 (flagged — no payment at all)
('LI-007', 'FL-009', 'Base Room Rent – Triple',      9000.0, '2024-09-15'),

-- FL-010: Ali Feb-2025 (Single + AC)
('LI-008', 'FL-010', 'Base Room Rent – Single',     15000.0, '2025-02-15'),
('LI-009', 'FL-010', 'AC Surcharge',                 2000.0, '2025-02-15'),

-- FL-011: Sara Feb-2025 (Single + Food) — overdue
('LI-010', 'FL-011', 'Base Room Rent – Single',     15000.0, '2025-02-15'),
('LI-011', 'FL-011', 'Food Plan Surcharge',          3500.0, '2025-02-15'),

-- FL-015: Hina Feb-2025 — scholarship will reduce this
('LI-012', 'FL-015', 'Base Room Rent – Double',     12000.0, '2025-02-15'),
('LI-013', 'FL-015', 'AC Surcharge',                 2000.0, '2025-02-15'),
('LI-014', 'FL-015', 'Food Plan Surcharge',          3500.0, '2025-02-15'),

-- FL-016: Kamran Feb-2025 (flagged again)
('LI-015', 'FL-016', 'Base Room Rent – Triple',      9000.0, '2025-02-15');

-- ============================================================
-- SECTION 7 : FEE ADJUSTMENTS
-- Shows Discount, Scholarship, and Penalty in the UI
-- ============================================================

INSERT IGNORE INTO FeeAdjustment
    (adjustmentId, ledgerId, adjustmentType, reason, amount, appliedDate, appliedBy)
VALUES
-- Scholarship for Hina (FL-015) — 30% off base rent
('FA-001', 'FL-015', 'Scholarship', 'Merit scholarship – top 5% GPA',       -3600.0, '2025-02-16', 'ADMIN-01'),

-- Discount for Ali (FL-001) — early payment discount
('FA-002', 'FL-001', 'Discount',    'Early payment discount – 5%',           -850.0,  '2024-09-20', 'ADMIN-01'),

-- Penalty for Kamran (FL-009) — late fee
('FA-003', 'FL-009', 'Penalty',     'Late payment penalty – 30 days overdue', 900.0,  '2024-10-16', 'ADMIN-01'),

-- Penalty for Kamran (FL-016) — repeat late fee
('FA-004', 'FL-016', 'Penalty',     'Late payment penalty – 45 days overdue', 1350.0, '2025-03-30', 'ADMIN-01');

-- ============================================================
-- SECTION 8 : PAYMENTS
-- Shows full payments, partial payment, and zero payment (flagged)
-- ============================================================

INSERT IGNORE INTO Payment
    (paymentId, ledgerId, amount, paymentDate, method, referenceNumber)
VALUES
-- Sep-2024 settled payments
('PY-001', 'FL-001', 16150.0, '2024-09-20', 'BankTransfer', 'TXN-2024-0001'),  -- 17000 – 850 discount
('PY-002', 'FL-002', 18500.0, '2024-09-22', 'Online',        'TXN-2024-0002'),
('PY-003', 'FL-003', 12000.0, '2024-09-23', 'Cash',          'TXN-2024-0003'),
('PY-004', 'FL-004', 12000.0, '2024-09-23', 'BankTransfer',  'TXN-2024-0004'),
('PY-005', 'FL-005', 14000.0, '2024-09-24', 'Online',        'TXN-2024-0005'),
('PY-006', 'FL-006', 14000.0, '2024-09-24', 'Online',        'TXN-2024-0006'),
('PY-007', 'FL-007',  9000.0, '2024-09-25', 'Cash',          'TXN-2024-0007'),

-- Zara partial payment (FL-008) — paid half, still outstanding
('PY-008', 'FL-008',  5000.0, '2024-09-28', 'Cash',          'TXN-2024-0008'),

-- Kamran paid nothing in Sep (FL-009) — intentionally absent for flagged demo

-- Feb-2025 payments
('PY-009', 'FL-010', 17000.0, '2025-02-18', 'BankTransfer',  'TXN-2025-0001'),  -- Ali paid
('PY-010', 'FL-012',  6000.0, '2025-02-20', 'Cash',          'TXN-2025-0002'),  -- Bilal partial
('PY-011', 'FL-014', 14000.0, '2025-02-19', 'Online',        'TXN-2025-0003');  -- Omar paid

-- ============================================================
-- SECTION 9 : AUDIT LOG
-- Realistic trail of admin actions shown in Audit Log view
-- ============================================================

INSERT IGNORE INTO AuditLog
    (logId, eventType, entityType, entityId, performedBy, eventTimestamp, details)
VALUES
(1,  'RESIDENT_ENROLLED',    'Resident',       'RS-001', 'ADMIN-01', '2024-09-01 09:00:00', 'New resident Ali Hassan enrolled'),
(2,  'RESIDENT_ENROLLED',    'Resident',       'RS-002', 'ADMIN-01', '2024-09-01 09:05:00', 'New resident Sara Khan enrolled'),
(3,  'RESIDENT_ENROLLED',    'Resident',       'RS-003', 'ADMIN-01', '2024-09-01 09:10:00', 'New resident Bilal Ahmed enrolled'),
(4,  'RESIDENT_ENROLLED',    'Resident',       'RS-009', 'ADMIN-01', '2024-09-01 09:30:00', 'New resident Kamran Javed enrolled'),
(5,  'ROOM_ALLOCATED',       'RoomAllocation', 'AL-001', 'SYSTEM',   '2024-09-10 10:00:00', 'RS-001 allocated to RM-102 (score: 91.5)'),
(6,  'ROOM_ALLOCATED',       'RoomAllocation', 'AL-002', 'SYSTEM',   '2024-09-10 10:01:00', 'RS-002 allocated to RM-103 (score: 88.0)'),
(7,  'ROOM_ALLOCATED',       'RoomAllocation', 'AL-006', 'SYSTEM',   '2024-09-10 10:05:00', 'RS-007 allocated to RM-301 (score: 68.0)'),
(8,  'ROOM_ALLOCATED',       'RoomAllocation', 'AL-008', 'SYSTEM',   '2024-09-10 10:07:00', 'RS-009 allocated to RM-301 (score: 65.0)'),
(9,  'FEE_GENERATED',        'FeeLedger',      'FL-001', 'SYSTEM',   '2024-09-15 08:00:00', 'Sep-2024 ledger generated for RS-001: PKR 17,000'),
(10, 'PAYMENT_RECEIVED',     'Payment',        'PY-001', 'ADMIN-01', '2024-09-20 14:22:00', 'Full payment received from RS-001 (early discount applied)'),
(11, 'ADJUSTMENT_APPLIED',   'FeeAdjustment',  'FA-001', 'ADMIN-01', '2025-02-16 11:00:00', 'Scholarship applied to RS-006 Feb-2025 ledger: -PKR 3,600'),
(12, 'ADJUSTMENT_APPLIED',   'FeeAdjustment',  'FA-003', 'ADMIN-01', '2024-10-16 09:00:00', 'Late penalty applied to RS-009: +PKR 900'),
(13, 'RESIDENT_FLAGGED',     'Resident',       'RS-009', 'ADMIN-01', '2024-10-17 09:30:00', 'RS-009 flagged due to non-payment of Sep-2024 fee'),
(14, 'ROOM_TRANSFERRED',     'RoomAllocation', 'AL-010', 'ADMIN-01', '2024-11-02 11:15:00', 'RS-004 transferred from RM-204 to RM-302 (compatibility improved: 55 → 84)'),
(15, 'SIMULATION_RUN',       'SimulationSession','SIM-01','ADMIN-01','2025-01-10 15:00:00', 'Allocation simulation run for Feb-2025 intake (8 residents, 12 rooms)'),
(16, 'RESIDENT_ENROLLED',    'Resident',       'RS-010', 'ADMIN-01', '2025-02-01 10:00:00', 'New applicant Nadia Sheikh registered – status Pending'),
(17, 'FEE_GENERATED',        'FeeLedger',      'FL-011', 'SYSTEM',   '2025-02-15 08:00:00', 'Feb-2025 ledger generated for RS-002: PKR 18,500'),
(18, 'PAYMENT_RECEIVED',     'Payment',        'PY-009', 'ADMIN-01', '2025-02-18 16:45:00', 'Full payment received from RS-001 for Feb-2025'),
(19, 'ADJUSTMENT_APPLIED',   'FeeAdjustment',  'FA-004', 'ADMIN-01', '2025-03-30 10:00:00', 'Repeat late penalty applied to RS-009: +PKR 1,350');

-- ============================================================
-- SECTION 10 : SIMULATION SESSION  (for SimulationView demo)
-- ============================================================

INSERT IGNORE INTO SimulationSession
    (sessionId, createdBy, createdAt, parameters, scope, resultSummary, status)
VALUES
(
  'SIM-01',
  'ADMIN-01',
  '2025-01-10 15:00:00',
  '{"algorithm":"compatibility","weightSleep":0.3,"weightClean":0.2,"weightPersonality":0.2,"weightRoom":0.3}',
  'All unallocated residents vs all available rooms – Feb-2025 intake',
  'Allocated 8 residents; avg compatibility score 78.2; 2 rooms remain available; 0 conflicts',
  'Completed'
);

-- ============================================================
-- END OF DEMO DATA
-- ============================================================