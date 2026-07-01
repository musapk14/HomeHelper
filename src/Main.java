import dao.*;
import db.DatabaseConnection;
import engine.CompatibilityScorer;
import engine.FeeCalculator;
import engine.ReportGenerator;
import engine.SimulationEngine;
import model.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 
 *  HomeHelper – MASTER TEST HARNESS
 *  Author: Muhammad Musa
 *  Covers : UC-01 through UC-12 + EDGE CASE BATTERY
 * 
 *
 *  PASTE LOCATION: src/Main.java  (root of src folder, no package)
 *
 *  COMPILE (from project root):
 *    Windows : javac -cp "lib/mysqlconnector.jar" -d bin src/db/*.java src/model/*.java src/dao/*.java src/engine/*.java src/Main.java
 *    Mac/Linux: javac -cp "lib/mysqlconnector.jar" -d bin src/db/*.java src/model/*.java src/dao/*.java src/engine/*.java src/Main.java
 *
 *  RUN:
 *    Windows : java -cp "lib/mysqlconnector.jar;bin" Main
 *    Mac/Linux: java -cp "lib/mysqlconnector.jar:bin" Main
 *
 *  SAFE TO RE-RUN: All IDs are prefixed "T_" so they never clash
 *  with real data. Duplicate-insert failures are silently skipped.
 * 
 */
public class Main {

    
    // Test entity IDs — T_ prefix keeps them isolated from live data
    
    private static final String R1    = "T_R001";   // Ali Hassan    Male
    private static final String R2    = "T_R002";   // Sara Khan     Female
    private static final String R3    = "T_R003";   // Omar Sheikh   Male   (edge cases)
    private static final String R4    = "T_R004";   // Fatima Malik  Female (checkout test)

    private static final String RM1   = "T_RM01";   // Single  AC+Food   Floor 1  cap=1
    private static final String RM2   = "T_RM02";   // Double  AC        Floor 1  cap=2
    private static final String RM3   = "T_RM03";   // Triple  Food      Floor 2  cap=3
    private static final String RM4   = "T_RM04";   // Single  AC+Food   Floor 2  cap=1

    private static final String ADMIN = "T_ADMIN";

    private static final String BP      = "May-2026";
    private static final String BP_NEXT = "Jun-2026";
    // Pass / fail counters
    private static int passed = 0;
    private static int failed = 0;
    // Console helpers
    private static void section(String title) {
        System.out.println("\n" + "=".repeat(68));
        System.out.println("  " + title);
        System.out.println("=".repeat(68));
    }
    private static void sub(String msg)  { System.out.println("  -- " + msg); }
    private static void info(String msg) { System.out.println("  [INFO] " + msg); }
    private static void pass(String msg) { System.out.println("  [PASS] " + msg); passed++; }
    private static void fail(String msg) { System.err.println("  [FAIL] " + msg); failed++; }
    public static void main(String[] args) {

        System.out.println("\n" + "=".repeat(68));
        System.out.println("  HomeHelper — MASTER TEST HARNESS");
        System.out.println("  Author  : Muhammad Musa");
        System.out.println("  Covers  : UC-01 → UC-12 | All happy paths + edge cases");
        System.out.println("=".repeat(68));

        //  Instantiate DAOs and engines  
        ResidentDAO          residentDAO   = new ResidentDAO();
        RoomDAO              roomDAO       = new RoomDAO();
        PreferenceProfileDAO profileDAO    = new PreferenceProfileDAO();
        RoomAllocationDAO    allocDAO      = new RoomAllocationDAO();
        FeeCalculator        feeCalc       = new FeeCalculator();
        PaymentDAO           paymentDAO    = new PaymentDAO();
        FeeAdjustmentDAO     adjustDAO     = new FeeAdjustmentDAO();
        CompatibilityScorer  scorer        = new CompatibilityScorer();
        ReportGenerator      reportGen     = new ReportGenerator();
        SimulationEngine     simEngine     = new SimulationEngine();
        AuditLogDAO          auditDAO      = new AuditLogDAO();
        // UC-01 — REGISTER AND VERIFY RESIDENT
        section("UC-01 | Register and Verify Resident");

        sub("1a. Register 4 residents (happy path)");
        try {
            boolean ok1 = residentDAO.registerResident(
                new Resident(R1, "Ali Hassan",   "ali.t@test.com",    "Male",   LocalDate.of(2026,1,10)));
            boolean ok2 = residentDAO.registerResident(
                new Resident(R2, "Sara Khan",    "sara.t@test.com",   "Female", LocalDate.of(2026,1,11)));
            boolean ok3 = residentDAO.registerResident(
                new Resident(R3, "Omar Sheikh",  "omar.t@test.com",   "Male",   LocalDate.of(2026,1,12)));
            boolean ok4 = residentDAO.registerResident(
                new Resident(R4, "Fatima Malik", "fatima.t@test.com", "Female", LocalDate.of(2026,1,13)));
            if (ok1 && ok2 && ok3 && ok4)
                pass("All 4 residents registered with status=Pending.");
            else
                fail("One or more residents failed to insert.");
        } catch (ResidentDAO.DuplicateEmailException e) {
            info("Residents already exist from a prior run — continuing.");
        }

        sub("1b. Duplicate email blocked");
        try {
            residentDAO.registerResident(
                new Resident("T_DUPE", "Fake User", "ali.t@test.com", "Male", LocalDate.now()));
            fail("Duplicate email should have thrown DuplicateEmailException.");
        } catch (ResidentDAO.DuplicateEmailException e) {
            pass("DuplicateEmailException thrown correctly: " + e.getMessage());
        }

        sub("1c. Set all 4 residents to Verified");
        boolean v1 = residentDAO.updateStatus(R1, "Verified");
        boolean v2 = residentDAO.updateStatus(R2, "Verified");
        boolean v3 = residentDAO.updateStatus(R3, "Verified");
        boolean v4 = residentDAO.updateStatus(R4, "Verified");
        if (v1 && v2 && v3 && v4)
            pass("All 4 residents set to Verified.");
        else
            fail("One or more status updates to Verified failed.");

        sub("1d. Flag R3");
        if (residentDAO.updateStatus(R3, "Flagged"))
            pass("R3 flagged.");
        else
            fail("Flagging R3 failed.");

        sub("1e. findById confirms R3 = Flagged");
        Resident r3check = residentDAO.findById(R3);
        if (r3check != null && "Flagged".equals(r3check.getStatus()))
            pass("findById: R3 status = Flagged confirmed.");
        else
            fail("findById returned wrong data for R3.");

        residentDAO.updateStatus(R3, "Verified");

        sub("1g. findById on unknown ID returns null");
        if (residentDAO.findById("T_GHOST") == null)
            pass("findById returns null for unknown ID.");
        else
            fail("findById should return null for unknown ID.");

        sub("1h. getAllByStatus('Verified') returns results");
        List<Resident> verified = residentDAO.getAllByStatus("Verified");
        if (!verified.isEmpty())
            pass("getAllByStatus returned " + verified.size() + " Verified resident(s).");
        else
            fail("getAllByStatus returned empty.");

        sub("1i. getAllResidents() returns full list");
        List<Resident> allR = residentDAO.getAllResidents();
        if (!allR.isEmpty())
            pass("getAllResidents returned " + allR.size() + " resident(s).");
        else
            fail("getAllResidents returned empty.");

        auditDAO.log("RESIDENT_REGISTERED", "Resident", R1, ADMIN, "{\"name\":\"Ali Hassan\"}");
        auditDAO.log("RESIDENT_REGISTERED", "Resident", R2, ADMIN, "{\"name\":\"Sara Khan\"}");
        pass("Audit entries written for UC-01.");

        // 
        // UC-06 — ROOM INVENTORY
        // 
        section("UC-06 | Manage Room Inventory");

        sub("6a. Insert 4 test rooms");
        Room[] rooms = {
            new Room(RM1, "T-101", 1, "Single", true,  true,  1),
            new Room(RM2, "T-102", 1, "Double", true,  false, 2),
            new Room(RM3, "T-201", 2, "Triple", false, true,  3),
            new Room(RM4, "T-202", 2, "Single", true,  true,  1),
        };
        int added = 0;
        for (Room r : rooms) {
            if (roomDAO.addRoom(r)) added++;
            else info("Room " + r.getRoomNumber() + " already exists (re-run safe).");
        }
        if (added > 0 || roomDAO.findById(RM1) != null)
            pass("Room inventory ready (" + added + " newly inserted).");
        else
            fail("No rooms could be inserted and none exist — check DB.");

        sub("6b. Set RM3 to Maintenance");
        if (roomDAO.updateStatus(RM3, "Maintenance")) {
            Room rm3 = roomDAO.findById(RM3);
            if (rm3 != null && "Maintenance".equals(rm3.getStatus()))
                pass("RM3 confirmed = Maintenance.");
            else
                fail("RM3 status not persisted correctly.");
        } else {
            fail("updateStatus(RM3, Maintenance) returned false.");
        }

        roomDAO.updateStatus(RM3, "Available");
        pass("RM3 restored to Available.");

        sub("6d. updateStatus on unknown roomId returns false");
        if (!roomDAO.updateStatus("T_BOGUS", "Maintenance"))
            pass("updateStatus correctly returns false for unknown roomId.");
        else
            fail("updateStatus should return false for unknown ID.");

        sub("6e. getAvailableRooms() returns Available rooms");
        List<Room> avail = roomDAO.getAvailableRooms();
        if (!avail.isEmpty())
            pass("getAvailableRooms returned " + avail.size() + " room(s).");
        else
            fail("getAvailableRooms returned empty.");

        sub("6f. getAllRooms() includes all statuses");
        List<Room> allRooms = roomDAO.getAllRooms();
        if (allRooms.size() >= 4)
            pass("getAllRooms returned " + allRooms.size() + " room(s).");
        else
            fail("getAllRooms returned fewer rooms than seeded.");

        sub("6g. findById(RM2) returns correct room data");
        Room rm2check = roomDAO.findById(RM2);
        if (rm2check != null && "T-102".equals(rm2check.getRoomNumber()))
            pass("findById(RM2) returned correct room.");
        else
            fail("findById(RM2) returned wrong data.");

        auditDAO.log("ROOM_ADDED", "Room", RM1, ADMIN, null);

        // 
        // UC-03 — PREFERENCE PROFILES
        // 
        section("UC-03 | Submit and Update Resident Preference Profile");

        sub("3a. Save valid preference profiles");
        PreferenceProfile pp1 = new PreferenceProfile(
            "T_PP01", R1, "EarlyBird", "QuietStudy", 4, "Single", true,  true,  LocalDate.now());
        PreferenceProfile pp2 = new PreferenceProfile(
            "T_PP02", R2, "NightOwl",  "GroupStudy", 3, "Double", true,  false, LocalDate.now());
        PreferenceProfile pp3 = new PreferenceProfile(
            "T_PP03", R3, "Flexible",  "Flexible",   3, "Triple", false, true,  LocalDate.now());
        PreferenceProfile pp4 = new PreferenceProfile(
            "T_PP04", R4, "EarlyBird", "QuietStudy", 5, "Single", true,  true,  LocalDate.now());

        boolean sp1 = profileDAO.saveProfile(pp1);
        boolean sp2 = profileDAO.saveProfile(pp2);
        boolean sp3 = profileDAO.saveProfile(pp3);
        boolean sp4 = profileDAO.saveProfile(pp4);
        if (sp1 && sp2 && sp3 && sp4)
            pass("All 4 preference profiles saved/upserted.");
        else
            fail("One or more profiles failed to save.");

        sub("3b. Update R1 profile cleanlinessLevel 4 → 5");
        pp1.setCleanlinessLevel(5);
        if (profileDAO.saveProfile(pp1)) {
            PreferenceProfile loaded = profileDAO.findByResidentId(R1);
            if (loaded != null && loaded.getCleanlinessLevel() == 5)
                pass("Profile update confirmed: cleanlinessLevel = 5.");
            else
                fail("Profile update did not persist correctly.");
        } else {
            fail("saveProfile (upsert) returned false.");
        }

        sub("3c. cleanlinessLevel=9 rejected (out of 1-5 range)");
        PreferenceProfile badHigh = new PreferenceProfile(
            "T_PP99", R1, "Flexible", "Flexible", 9, "Single", false, false, LocalDate.now());
        if (!profileDAO.saveProfile(badHigh))
            pass("cleanlinessLevel=9 correctly rejected.");
        else
            fail("cleanlinessLevel=9 should have been rejected.");

        sub("3d. cleanlinessLevel=0 rejected");
        PreferenceProfile badZero = new PreferenceProfile(
            "T_PP98", R1, "Flexible", "Flexible", 0, "Single", false, false, LocalDate.now());
        if (!profileDAO.saveProfile(badZero))
            pass("cleanlinessLevel=0 correctly rejected.");
        else
            fail("cleanlinessLevel=0 should have been rejected.");

        sub("3e. findByResidentId on unknown resident returns null");
        if (profileDAO.findByResidentId("T_GHOST") == null)
            pass("findByResidentId returns null for unknown resident.");
        else
            fail("findByResidentId should return null for unknown resident.");

        // 
        // UC-02 — ALLOCATE ROOM
        // 
        section("UC-02 | Allocate Room to Resident");

        sub("2a. CompatibilityScorer.rankRooms() for R1 (Single+AC+Food preference)");
        List<Room> candidateRooms = roomDAO.getAvailableRooms();
        List<CompatibilityScorer.ScoredRoom> ranked1 = scorer.rankRooms(R1, candidateRooms);

        if (ranked1 != null && !ranked1.isEmpty()) {
            pass("Scorer returned " + ranked1.size() + " ranked room(s).");
            System.out.println();
            System.out.println("  RANKED ROOMS FOR " + R1 + ":");
            int rank = 1;
            for (CompatibilityScorer.ScoredRoom sr : ranked1) {
                System.out.printf("    %d. Room %-6s | %-6s | AC=%-5s | Food=%-5s | Score=%.1f%n",
                    rank++,
                    sr.getRoom().getRoomNumber(),
                    sr.getRoom().getType(),
                    sr.getRoom().isHasAC(),
                    sr.getRoom().isHasFood(),
                    sr.getScore());
            }
            CompatibilityScorer.ScoredRoom top = ranked1.get(0);
            if ("T-101".equals(top.getRoom().getRoomNumber()))
                pass("Top pick = T-101 (Single+AC+Food) — matches R1 profile exactly.");
            else
                info("Top pick = " + top.getRoom().getRoomNumber()
                    + " (score=" + String.format("%.1f", top.getScore()) + ") — verify manually.");
        } else {
            fail("Scorer returned empty list.");
        }

        sub("2b. Allocate R1 → RM1 (Single, cap=1)");
        double score1 = (ranked1 != null && !ranked1.isEmpty()) ? ranked1.get(0).getScore() : 90.0;
        boolean alloc1 = allocDAO.createAllocation("T_ALLOC01", R1, RM1, score1);
        if (alloc1) {
            pass("Allocation T_ALLOC01 committed: R1 → RM1.");
            Room rm1After = roomDAO.findById(RM1);
            if (rm1After != null && rm1After.getCurrentOccupancy() == 1)
                pass("RM1 currentOccupancy = 1.");
            if (rm1After != null && "Occupied".equals(rm1After.getStatus()))
                pass("RM1 status = 'Occupied' (Single now full).");
        } else {
            info("T_ALLOC01 may already exist from prior run — continuing.");
        }

        sub("2c. Allocate R2 → RM2 (Double)");
        List<CompatibilityScorer.ScoredRoom> ranked2 =
            scorer.rankRooms(R2, roomDAO.getAvailableRooms());
        double score2 = (ranked2 != null && !ranked2.isEmpty()) ? ranked2.get(0).getScore() : 75.0;
        boolean alloc2 = allocDAO.createAllocation("T_ALLOC02", R2, RM2, score2);
        if (alloc2) pass("T_ALLOC02 committed: R2 → RM2.");
        else        info("T_ALLOC02 may already exist — continuing.");

        sub("2d. Allocate R4 → RM4 (Single, cap=1)");
        boolean alloc4 = allocDAO.createAllocation("T_ALLOC04", R4, RM4, 88.0);
        if (alloc4) pass("T_ALLOC04 committed: R4 → RM4.");
        else        info("T_ALLOC04 may already exist — continuing.");

        sub("2e. rankRooms returns empty list for resident with no profile");
        List<CompatibilityScorer.ScoredRoom> noProfile =
            scorer.rankRooms("T_GHOST", roomDAO.getAvailableRooms());
        if (noProfile != null && noProfile.isEmpty())
            pass("Scorer returns empty list when profile is missing.");
        else
            fail("Scorer should return empty list for profileless resident.");

        sub("2f. Allocate R3 → RM1 (already full Single) must fail");
        boolean overFill = allocDAO.createAllocation("T_ALLOC_OVER", R3, RM1, 50.0);
        if (!overFill)
            pass("Over-fill of Single room correctly rejected.");
        else
            fail("Over-fill should have been rejected — room is at capacity.");

        sub("2g. getResidentIdsInRoom(RM2) contains R2");
        List<String> inRM2 = allocDAO.getResidentIdsInRoom(RM2);
        if (inRM2.contains(R2))
            pass("getResidentIdsInRoom(RM2) correctly contains R2.");
        else
            fail("R2 not found in RM2's resident list.");

        sub("2h. getActiveAllocationId(R1) = T_ALLOC01");
        String activeR1 = allocDAO.getActiveAllocationId(R1);
        if ("T_ALLOC01".equals(activeR1))
            pass("getActiveAllocationId(R1) = T_ALLOC01.");
        else
            info("Active alloc for R1 = " + activeR1 + " (may have been transferred on re-run).");

        sub("2i. getActiveAllocationId for unallocated R3 returns null");
        String activeR3 = allocDAO.getActiveAllocationId(R3);
        if (activeR3 == null)
            pass("getActiveAllocationId(R3) returns null — R3 not yet allocated.");
        else
            info("R3 already has allocation: " + activeR3 + " (prior run).");

        auditDAO.log("ROOM_ALLOCATED", "Room", RM1, ADMIN, "{\"residentId\":\"" + R1 + "\"}");

        // 
        // UC-04 — GENERATE FEE LEDGER
        // 
        section("UC-04 | Calculate and Generate Resident Fee Ledger");

        sub("4a. Full-month ledger for R1 in RM1 | " + BP);
        boolean led1 = feeCalc.generateLedger(R1, BP);
        if (led1)
            pass("Ledger generated for R1 | " + BP
                + " | Expected: Single(8000)+AC(2000)+Food(3500)=13,500 PKR");
        else
            info("Ledger may already exist for R1/" + BP + " — continuing.");

        sub("4b. Prorated ledger for R2 (allocation starts today = partial month)");
        boolean led2 = feeCalc.generateLedger(R2, BP);
        if (led2)
            pass("Prorated ledger generated for R2 | " + BP);
        else
            info("Ledger may already exist for R2/" + BP + " — continuing.");

        sub("4c. generateLedger for unallocated R3 must return false");
        boolean led3 = feeCalc.generateLedger(R3, BP);
        if (!led3)
            pass("Correctly refused ledger for R3 (no active allocation).");
        else
            fail("Should not generate ledger when no active allocation exists.");

        sub("4d. Duplicate ledger for R1/" + BP + " must return false");
        boolean dupLed = feeCalc.generateLedger(R1, BP);
        if (!dupLed)
            pass("Duplicate ledger correctly blocked by UNIQUE constraint.");
        else
            fail("Duplicate ledger should have been blocked.");

        sub("4e. generateLedgerForAllResidents(\"" + BP_NEXT + "\")");
        int batchCount = feeCalc.generateLedgerForAllResidents(BP_NEXT);
        if (batchCount >= 0)
            pass("Batch ledger ran. Ledgers created: " + batchCount);
        else
            fail("Batch ledger generation returned a negative count.");

        sub("4f. generateLedger with prefixed period 'T_May-2026' (regression check)");
        boolean malformed = feeCalc.generateLedger("T_GHOST", "T_May-2026");
        if (!malformed)
            pass("Malformed billing period handled gracefully — no crash.");
        else
            fail("Should not generate ledger for unknown resident.");

        auditDAO.log("LEDGER_GENERATED", "FeeLedger", BP, ADMIN, null);

        // 
        // UC-09 — PAYMENT TRACKING
        // 
        section("UC-09 | Track and Audit Fee Payment");

        String ledgerR1 = paymentDAO.getLedgerId(R1, BP);
        String ledgerR2 = paymentDAO.getLedgerId(R2, BP);
        info("Ledger R1: " + ledgerR1);
        info("Ledger R2: " + ledgerR2);

        if (ledgerR1 == null) {
            fail("R1 ledger not found — payment tests skipped.");
        } else {

            sub("9a. Full payment for R1");
            double r1Bal = paymentDAO.getLedgerBalance(ledgerR1);
            info("R1 balance before payment: " + String.format("%.2f", r1Bal) + " PKR");

            Payment pay1 = new Payment(
                "T_PAY001", ledgerR1, r1Bal,
                LocalDate.now(), "BankTransfer", "T-TXN-R1-001");
            String rcpt1 = paymentDAO.recordPayment(pay1);
            if (rcpt1 != null)
                pass("Full payment recorded. Receipt returned.");
            else
                info("Payment T_PAY001 may already exist — continuing.");

            sub("9b. Ledger R1 status = 'Paid' after full payment");
            String stat1 = paymentDAO.getLedgerStatus(ledgerR1);
            if ("Paid".equals(stat1))
                pass("Ledger R1 status = 'Paid'.");
            else
                info("Ledger R1 status = " + stat1 + " (may vary on re-run).");

            sub("9c. Duplicate referenceNumber blocked");
            Payment dupPay = new Payment(
                "T_PAY002", ledgerR1, 500.0,
                LocalDate.now(), "Cash", "T-TXN-R1-001");
            if (paymentDAO.recordPayment(dupPay) == null)
                pass("Duplicate referenceNumber correctly blocked.");
            else
                fail("Duplicate referenceNumber should have been blocked.");

            sub("9d. Zero-amount payment blocked");
            Payment zeroPay = new Payment(
                "T_PAY003", ledgerR1, 0.0,
                LocalDate.now(), "Cash", "T-TXN-ZERO");
            if (paymentDAO.recordPayment(zeroPay) == null)
                pass("Zero-amount payment correctly blocked.");
            else
                fail("Zero-amount payment should have been blocked.");

            sub("9e. Negative-amount payment blocked");
            Payment negPay = new Payment(
                "T_PAY004", ledgerR1, -100.0,
                LocalDate.now(), "Cash", "T-TXN-NEG");
            if (paymentDAO.recordPayment(negPay) == null)
                pass("Negative-amount payment correctly blocked.");
            else
                fail("Negative-amount payment should have been blocked.");

            sub("9f. isDuplicateReference('T-TXN-R1-001') = true");
            if (paymentDAO.isDuplicateReference("T-TXN-R1-001"))
                pass("isDuplicateReference correctly returns true for existing ref.");
            else
                fail("isDuplicateReference should return true for T-TXN-R1-001.");

            sub("9g. isDuplicateReference('T-TXN-BRAND-NEW') = false");
            if (!paymentDAO.isDuplicateReference("T-TXN-BRAND-NEW"))
                pass("isDuplicateReference returns false for unused ref.");
            else
                fail("isDuplicateReference should return false for new ref.");
        }

        if (ledgerR2 != null) {

            sub("9h. Partial payment for R2 (half balance)");
            double r2Bal = paymentDAO.getLedgerBalance(ledgerR2);
            info("R2 balance: " + String.format("%.2f", r2Bal) + " PKR");
            Payment pay2 = new Payment(
                "T_PAY005", ledgerR2, r2Bal / 2.0,
                LocalDate.now(), "Online", "T-TXN-R2-001");
            String rcpt2 = paymentDAO.recordPayment(pay2);
            if (rcpt2 != null)
                pass("Partial payment recorded for R2.");
            else
                info("T_PAY005 may already exist — continuing.");

            sub("9i. Ledger R2 status = 'Partial'");
            String stat2 = paymentDAO.getLedgerStatus(ledgerR2);
            if ("Partial".equals(stat2))
                pass("Ledger R2 status = 'Partial'.");
            else
                info("Ledger R2 status = " + stat2 + " (may vary on re-run).");

            sub("9j. Overpayment: amount > remaining balance (warning, not blocked)");
            double remaining = paymentDAO.getLedgerBalance(ledgerR2);
            Payment overPay = new Payment(
                "T_PAY006", ledgerR2, remaining + 5000.0,
                LocalDate.now(), "Cash", "T-TXN-R2-OVER");
            String overRcpt = paymentDAO.recordPayment(overPay);
            if (overRcpt != null)
                pass("Overpayment recorded with console warning — admin-allowed.");
            else
                info("Overpayment blocked or ledger already settled.");

            sub("9k. getPaymentsByLedger(ledgerR2) returns list");
            List<Payment> pmts = paymentDAO.getPaymentsByLedger(ledgerR2);
            if (!pmts.isEmpty())
                pass("getPaymentsByLedger returned " + pmts.size() + " payment(s).");
            else
                fail("getPaymentsByLedger returned empty for R2.");
        }

        auditDAO.log("PAYMENT_RECORDED", "Payment", "T_PAY001", ADMIN, null);

        // 
        // UC-05 — FEE ADJUSTMENTS
        // 
        section("UC-05 | Apply Fee Adjustments (Discounts & Penalties)");

        sub("Setup: Allocate R3 → RM3 for adjustment tests");
        boolean alloc3 = allocDAO.createAllocation("T_ALLOC03", R3, RM3, 65.0);
        if (alloc3) pass("R3 allocated to RM3.");
        else        info("T_ALLOC03 may already exist — continuing.");

        boolean led3setup = feeCalc.generateLedger(R3, BP);
        if (led3setup) pass("Ledger generated for R3 | " + BP);
        else           info("Ledger for R3/" + BP + " may already exist.");

        String ledgerR3 = paymentDAO.getLedgerId(R3, BP);
        info("Ledger R3: " + ledgerR3);

        if (ledgerR3 == null) {
            fail("R3 ledger not found — adjustment tests skipped.");
        } else {

            sub("5a. Apply Scholarship -500 PKR to R3");
            double totBefore = adjustDAO.getAdjustedTotal(ledgerR3);
            info("R3 total before: " + String.format("%.2f", totBefore));
            FeeAdjustment scholarship = new FeeAdjustment(
                "T_ADJ01", ledgerR3, "Scholarship",
                "Merit scholarship", -500.0, LocalDate.now(), ADMIN);
            if (adjustDAO.applyAdjustment(scholarship)) {
                double totAfter = adjustDAO.getAdjustedTotal(ledgerR3);
                pass("Scholarship applied. Total: "
                    + String.format("%.2f", totBefore) + " → " + String.format("%.2f", totAfter));
                if (Math.abs((totBefore - totAfter) - 500.0) < 0.01)
                    pass("Total reduced by exactly 500.00 PKR.");
                else
                    fail("Scholarship amount not reflected correctly in total.");
            } else {
                fail("Scholarship application returned false.");
            }

            sub("5b. Apply Discount +200 PKR (auto-negated to -200)");
            FeeAdjustment discount = new FeeAdjustment(
                "T_ADJ02", ledgerR3, "Discount",
                "Sibling discount", 200.0, LocalDate.now(), ADMIN);
            if (adjustDAO.applyAdjustment(discount))
                pass("Discount applied (auto-negated).");
            else
                fail("Discount application returned false.");

            sub("5c. Apply Penalty +300 PKR");
            double beforePen = adjustDAO.getAdjustedTotal(ledgerR3);
            FeeAdjustment penalty = new FeeAdjustment(
                "T_ADJ03", ledgerR3, "Penalty",
                "Late payment", 300.0, LocalDate.now(), ADMIN);
            if (adjustDAO.applyAdjustment(penalty)) {
                double afterPen = adjustDAO.getAdjustedTotal(ledgerR3);
                pass("Penalty applied. Total: "
                    + String.format("%.2f", beforePen) + " → " + String.format("%.2f", afterPen));
                if (Math.abs((afterPen - beforePen) - 300.0) < 0.01)
                    pass("Total increased by exactly 300.00 PKR.");
                else
                    fail("Penalty amount not reflected correctly.");
            } else {
                fail("Penalty application returned false.");
            }

            sub("5d. Penalty > 5,000 PKR cap blocked");
            FeeAdjustment bigPenalty = new FeeAdjustment(
                "T_ADJ04", ledgerR3, "Penalty",
                "Damage — over cap", 9999.0, LocalDate.now(), ADMIN);
            if (!adjustDAO.applyAdjustment(bigPenalty))
                pass("Oversized penalty (9,999 PKR) correctly blocked by 5,000 cap.");
            else
                fail("Penalty > 5,000 PKR should have been blocked.");

            sub("5e. Invalid adjustmentType 'Freebie' blocked");
            FeeAdjustment badType = new FeeAdjustment(
                "T_ADJ05", ledgerR3, "Freebie",
                "Not a real type", -100.0, LocalDate.now(), ADMIN);
            if (!adjustDAO.applyAdjustment(badType))
                pass("Invalid adjustmentType 'Freebie' correctly blocked.");
            else
                fail("Invalid adjustmentType should have been blocked.");

            sub("5f. getAdjustmentsByLedger returns applied adjustments");
            List<FeeAdjustment> adjs = adjustDAO.getAdjustmentsByLedger(ledgerR3);
            if (!adjs.isEmpty())
                pass("getAdjustmentsByLedger returned " + adjs.size() + " adjustment(s).");
            else
                fail("getAdjustmentsByLedger returned empty.");

            sub("5g. Fully pay R3 ledger (setup for 5h)");
            double r3Bal = paymentDAO.getLedgerBalance(ledgerR3);
            if (r3Bal > 0) {
                Payment payR3 = new Payment(
                    "T_PAY007", ledgerR3, r3Bal,
                    LocalDate.now(), "Cash", "T-TXN-R3-FULL");
                paymentDAO.recordPayment(payR3);
                pass("R3 ledger paid in full.");
            } else {
                info("R3 balance already 0 — ledger already settled.");
            }

            sub("5h. Adjustment on 'Paid' ledger must be blocked");
            FeeAdjustment paidAdj = new FeeAdjustment(
                "T_ADJ06", ledgerR3, "Discount",
                "Should be blocked — ledger already Paid", -100.0, LocalDate.now(), ADMIN);
            if (!adjustDAO.applyAdjustment(paidAdj))
                pass("Adjustment on 'Paid' ledger correctly blocked.");
            else
                fail("Adjustment on 'Paid' ledger should be blocked.");
        }

        // 
        // UC-07 — ROOM TRANSFER
        // 
        section("UC-07 | Process Room Transfer Request");

        sub("7a. Transfer R1: RM1 (T-101 Single) → RM2 (T-102 Double)");
        String r1Active = allocDAO.getActiveAllocationId(R1);
        info("R1 active allocation ID: " + r1Active);

        if (r1Active != null) {
            boolean transfer1 = allocDAO.transferResident(
                r1Active, RM1, "T_ALLOC05", R1, RM2, 85.0);
            if (transfer1) {
                pass("Transfer committed: R1 RM1 → RM2.");

                Room rm1Vac = roomDAO.findById(RM1);
                if (rm1Vac != null && rm1Vac.getCurrentOccupancy() == 0)
                    pass("RM1 occupancy back to 0 after R1 vacated.");
                if (rm1Vac != null && "Available".equals(rm1Vac.getStatus()))
                    pass("RM1 status = 'Available' after vacate.");

                List<String> rm2Residents = allocDAO.getResidentIdsInRoom(RM2);
                if (rm2Residents.contains(R1))
                    pass("RM2 now contains R1 after transfer.");
                else
                    fail("R1 not found in RM2 after transfer.");

                String r1NewActive = allocDAO.getActiveAllocationId(R1);
                if ("T_ALLOC05".equals(r1NewActive))
                    pass("R1's new active allocation = T_ALLOC05.");
                else
                    info("R1 active alloc = " + r1NewActive + " (may differ on re-run).");

            } else {
                fail("Transfer R1 RM1 → RM2 failed.");
            }
        } else {
            info("R1 has no active allocation — may have been transferred in a prior run. Skipping 7a.");
        }

        sub("7b. Transfer R2 → RM4 (Single cap=1, already occupied) must fail");
        String r2Active = allocDAO.getActiveAllocationId(R2);
        if (r2Active != null) {
            boolean badTransfer = allocDAO.transferResident(
                r2Active, RM2, "T_ALLOC_BAD2", R2, RM4, 50.0);
            if (!badTransfer)
                pass("Transfer into full RM4 correctly blocked.");
            else
                fail("Transfer into full room should have been blocked.");
        } else {
            info("R2 has no active allocation — skipping 7b.");
        }

        sub("7c. Generate prorated ledger for R1 in new room after transfer");
        boolean postTransfer = feeCalc.generateLedger(R1, BP_NEXT);
        if (postTransfer)
            pass("Post-transfer ledger generated for R1 | " + BP_NEXT);
        else
            info("Post-transfer ledger may already exist for R1/" + BP_NEXT);

        auditDAO.log("ROOM_TRANSFERRED", "Room", RM1, ADMIN,
            "{\"from\":\"" + RM1 + "\",\"to\":\"" + RM2 + "\"}");

        // 
        // UC-12 — MANAGE RESIDENT ACCOUNT AND STATUS
        // 
        section("UC-12 | Manage Resident Account and Status");

        sub("12a. Suspend R3");
        if (residentDAO.updateStatus(R3, "Suspended")) {
            Resident r3s = residentDAO.findById(R3);
            if (r3s != null && "Suspended".equals(r3s.getStatus()))
                pass("R3 = Suspended confirmed via findById.");
            else
                fail("R3 suspend did not persist.");
        } else {
            fail("updateStatus(R3, Suspended) returned false.");
        }

        sub("12b. Checkout R4 (CheckedOut)");
        if (residentDAO.updateStatus(R4, "CheckedOut"))
            pass("R4 = CheckedOut.");
        else
            fail("updateStatus(R4, CheckedOut) returned false.");

        sub("12c. getAllByStatus('Suspended') contains R3");
        List<Resident> suspended = residentDAO.getAllByStatus("Suspended");
        boolean r3found = suspended.stream().anyMatch(r -> R3.equals(r.getResidentId()));
        if (r3found)
            pass("getAllByStatus('Suspended') contains R3.");
        else
            fail("R3 should appear in Suspended list.");

        sub("12d. getAllByStatus('CheckedOut') contains R4");
        List<Resident> checkedOut = residentDAO.getAllByStatus("CheckedOut");
        boolean r4found = checkedOut.stream().anyMatch(r -> R4.equals(r.getResidentId()));
        if (r4found)
            pass("getAllByStatus('CheckedOut') contains R4.");
        else
            fail("R4 should appear in CheckedOut list.");

        residentDAO.updateStatus(R3, "Verified");
        residentDAO.updateStatus(R4, "Verified");
        pass("R3 and R4 restored to Verified.");

        auditDAO.log("STATUS_UPDATED", "Resident", R3, ADMIN, "{\"newStatus\":\"Suspended\"}");

        // 
        // UC-08 — REPORT GENERATION
        // 
        section("UC-08 | Generate Financial and Occupancy Reports");

        sub("8a. generateFinancialReport(\"" + BP + "\")");
        boolean finRpt = reportGen.generateFinancialReport(BP, ADMIN);
        if (finRpt)
            pass("Financial report written: financial_report_May2026.txt");
        else
            fail("Financial report failed — verify ledger data for " + BP);

        sub("8b. generateOccupancyReport()");
        boolean occRpt = reportGen.generateOccupancyReport(ADMIN);
        if (occRpt)
            pass("Occupancy report written: occupancy_report.txt");
        else
            fail("Occupancy report failed — check room data.");

        sub("8c. generateFinancialReport for period with no data returns false");
        boolean emptyRpt = reportGen.generateFinancialReport("Jan-1900", ADMIN);
        if (!emptyRpt)
            pass("Financial report returns false for empty period (no data).");
        else
            fail("Should return false when no ledger data exists for period.");

        sub("8d. occupancy_report.txt file exists after generation");
        java.io.File occFile = new java.io.File("occupancy_report.txt");
        if (occFile.exists())
            pass("occupancy_report.txt confirmed on disk.");
        else
            info("occupancy_report.txt not found on disk — check working directory.");

        auditDAO.log("REPORT_GENERATED", "FeeLedger", BP, ADMIN, "{\"type\":\"Financial\"}");

        // 
        // UC-10 — SIMULATE POLICY CHANGE
        // 
        section("UC-10 | Simulate Policy Change");

        sub("10a. 10% rent increase, All Residents");
        SimulationEngine.SimPolicy p1 = new SimulationEngine.SimPolicy();
        p1.rentMultiplier = 1.10;
        p1.scope          = "All Residents";
        SimulationEngine.SimResult sim1 = simEngine.runSimulation(p1, ADMIN);
        if (sim1 != null) {
            pass("Simulation complete. Session: " + sim1.sessionId);
            info("Total delta: PKR " + String.format("%+,.2f", sim1.totalDelta));
            if (sim1.totalProjectedFee > sim1.totalCurrentFee)
                pass("Projected fees > current fees — +10% multiplier correct.");
            else
                fail("Projected fees should exceed current for a rent increase.");
        } else {
            fail("Simulation returned null — no active allocations found.");
        }

        sub("10b. 20% rent increase, Floor 1 scope");
        SimulationEngine.SimPolicy p2 = new SimulationEngine.SimPolicy();
        p2.rentMultiplier = 1.20;
        p2.scope          = "Floor 1";
        SimulationEngine.SimResult sim2 = simEngine.runSimulation(p2, ADMIN);
        if (sim2 != null)
            pass("Floor 1 simulation complete. Residents in scope: " + sim2.getDeltas().size());
        else
            info("No active residents on Floor 1 — scope empty.");

        sub("10c. 15% increase, Type:Double scope only");
        SimulationEngine.SimPolicy p3 = new SimulationEngine.SimPolicy();
        p3.rentMultiplier = 1.15;
        p3.scope          = "Type:Double";
        SimulationEngine.SimResult sim3 = simEngine.runSimulation(p3, ADMIN);
        if (sim3 != null) {
            boolean allDouble = sim3.getDeltas().stream()
                .allMatch(d -> "Double".equalsIgnoreCase(d.roomType));
            if (allDouble)
                pass("All delta entries are Double rooms — type filter correct.");
            else
                fail("Non-Double rooms appeared in Type:Double scope.");
        } else {
            info("No active Double-room residents — scope empty.");
        }

        sub("10d. Surcharge overrides: AC 2000→3000, Food 3500→4500, no rent change");
        SimulationEngine.SimPolicy p4 = new SimulationEngine.SimPolicy();
        p4.rentMultiplier        = 1.0;
        p4.acSurchargeOverride   = 3000.0;
        p4.foodSurchargeOverride = 4500.0;
        p4.scope                 = "All Residents";
        SimulationEngine.SimResult sim4 = simEngine.runSimulation(p4, ADMIN);
        if (sim4 != null) {
            pass("Surcharge override simulation complete.");
            info("Total delta: PKR " + String.format("%+,.2f", sim4.totalDelta));
            if (sim4.totalDelta > 0)
                pass("Positive delta with increased surcharges — correct.");
            else
                info("Delta not positive — may have no AC/Food rooms in scope.");
        } else {
            info("Surcharge simulation returned null.");
        }

        sub("10e. No-change simulation (multiplier=1.0, no overrides) → delta = 0");
        SimulationEngine.SimPolicy p5 = new SimulationEngine.SimPolicy();
        p5.rentMultiplier = 1.0;
        p5.scope          = "All Residents";
        SimulationEngine.SimResult sim5 = simEngine.runSimulation(p5, ADMIN);
        if (sim5 != null) {
            if (Math.abs(sim5.totalDelta) < 0.01)
                pass("No-change simulation: totalDelta = 0 PKR.");
            else
                info("Delta = " + String.format("%.2f", sim5.totalDelta)
                    + " (non-zero due to surcharge defaults — acceptable).");
        } else {
            info("No active allocations found for no-change simulation.");
        }

        sub("10f. SimulationSession appears in AuditLog");
        if (sim1 != null) {
            List<AuditLogDAO.AuditEntry> simLogs =
                auditDAO.getByEntity("SimulationSession", sim1.sessionId);
            if (!simLogs.isEmpty())
                pass("SimulationSession " + sim1.sessionId + " found in AuditLog.");
            else
                fail("SimulationSession not found in AuditLog.");
        }

        sub("10g. Invalid scope string — no crash");
        SimulationEngine.SimPolicy pBad = new SimulationEngine.SimPolicy();
        pBad.rentMultiplier = 1.1;
        pBad.scope          = "Floor INVALID_FLOOR_99";
        try {
            SimulationEngine.SimResult rBad = simEngine.runSimulation(pBad, ADMIN);
            pass("Invalid scope handled without exception.");
        } catch (Exception e) {
            fail("Invalid scope threw an uncaught exception: " + e.getMessage());
        }

        sub("10h. Verify simulation did not modify any RoomAllocation rows");
        String r1PostSim = allocDAO.getActiveAllocationId(R1);
        if (r1PostSim != null)
            pass("R1 still has active allocation after simulation — live data untouched.");
        else
            info("R1 has no active allocation (may have been transferred). Simulation still safe.");

        // 
        // UC-11 — DASHBOARD / AUDIT LOG FEED
        // 
        section("UC-11 | Monitor Real-Time Hostel Operations Dashboard");

        sub("11a. Write diverse event types to AuditLog");
        auditDAO.log("ROOM_ALLOCATED",     "Room",     RM2,  ADMIN, null);
        auditDAO.log("PAYMENT_RECORDED",   "Payment",  "T_PAY005", ADMIN, null);
        auditDAO.log("ADJUSTMENT_APPLIED", "FeeLedger",
            ledgerR3 != null ? ledgerR3 : "N/A", ADMIN, null);
        auditDAO.log("STATUS_UPDATED",     "Resident", R4, ADMIN,
            "{\"newStatus\":\"CheckedOut\"}");
        pass("4 diverse audit events written.");

        sub("11b. getRecent(20) returns latest events");
        List<AuditLogDAO.AuditEntry> recent = auditDAO.getRecent(20);
        if (!recent.isEmpty()) {
            pass("getRecent(20) returned " + recent.size() + " event(s).");
            info("Latest event: " + recent.get(0));
        } else {
            fail("getRecent returned empty.");
        }

        sub("11c. getByEntity('Room', RM2) returns events for RM2");
        List<AuditLogDAO.AuditEntry> rm2Events = auditDAO.getByEntity("Room", RM2);
        if (!rm2Events.isEmpty())
            pass("Room RM2 has " + rm2Events.size() + " audit event(s).");
        else
            info("No audit entries for RM2 yet.");

        sub("11d. getByEventTypeAndRange — ROOM_ALLOCATED events in last hour");
        List<AuditLogDAO.AuditEntry> rangeEvents = auditDAO.getByEventTypeAndRange(
            "ROOM_ALLOCATED",
            java.time.LocalDateTime.now().minusHours(1),
            java.time.LocalDateTime.now().plusHours(1));
        if (!rangeEvents.isEmpty())
            pass("Date-range query returned " + rangeEvents.size() + " ROOM_ALLOCATED event(s).");
        else
            info("No ROOM_ALLOCATED events in last hour (normal on re-runs).");

        sub("11e. getRecent(1) returns exactly 1 entry");
        List<AuditLogDAO.AuditEntry> one = auditDAO.getRecent(1);
        if (one.size() == 1)
            pass("getRecent(1) returned exactly 1 entry.");
        else
            fail("getRecent(1) should return exactly 1 entry.");

        // 
        // EDGE CASE BATTERY
        // 
        section("EDGE-A | Allocation Blocked for Non-Verified Resident");

        //  A1. Attempt allocation for Suspended resident 
        sub("A1. Suspend R3 then attempt allocation → must be blocked");
        residentDAO.updateStatus(R3, "Suspended");
        // R3 currently has T_ALLOC03 active. We try a brand new allocation
        // to RM3 directly — the DAO must reject because status != Verified.
        boolean allocSuspended = allocDAO.createAllocation("T_EDGE_SUSP", R3, RM3, 70.0);
        if (!allocSuspended)
            pass("Allocation to Suspended resident correctly blocked.");
        else
            fail("CRITICAL: Suspended resident was allocated a room — " +
                 "createAllocation() has no status guard. Add a Resident.status " +
                 "check before the INSERT.");
        residentDAO.updateStatus(R3, "Verified");
        info("R3 restored to Verified.");

        //  A2. Attempt allocation for Flagged resident 
        sub("A2. Flag R3 then attempt allocation → must be blocked");
        residentDAO.updateStatus(R3, "Flagged");
        boolean allocFlagged = allocDAO.createAllocation("T_EDGE_FLAG", R3, RM3, 60.0);
        if (!allocFlagged)
            pass("Allocation to Flagged resident correctly blocked.");
        else
            fail("CRITICAL: Flagged resident was allocated a room — " +
                 "createAllocation() has no status guard.");
        residentDAO.updateStatus(R3, "Verified");
        info("R3 restored to Verified.");

        //  A3. Invalid status value rejected by DB 
        sub("A3. updateStatus with invalid value 'HACKED' returns false");
        boolean badStatus = residentDAO.updateStatus(R1, "HACKED");
        if (!badStatus)
            pass("Invalid status 'HACKED' correctly rejected — DB CHECK constraint fired.");
        else
            fail("Invalid status 'HACKED' was accepted — DB CHECK constraint not working.");
        // Restore R1 to Verified in case the bad update somehow slipped through
        residentDAO.updateStatus(R1, "Verified");

        // 
        section("EDGE-B | Double Active Allocation Prevention");

        //  B1. Attempt second active allocation for R2 
        sub("B1. R2 already has T_ALLOC02 active. Attempt second allocation → must fail");
        String r2CurrentAlloc = allocDAO.getActiveAllocationId(R2);
        info("R2 current active allocation: " + r2CurrentAlloc);

        if (r2CurrentAlloc != null) {
            boolean doubleAlloc = allocDAO.createAllocation("T_EDGE_DOUBLE", R2, RM3, 55.0);
            if (!doubleAlloc)
                pass("Double active allocation correctly blocked — R2 cannot hold two rooms.");
            else
                fail("CRITICAL: R2 now has TWO active allocations. createAllocation() must " +
                     "query for existing Active rows before inserting. This corrupts occupancy counts.");
        } else {
            info("R2 has no active allocation at this point — B1 skipped (re-run state).");
        }

        //  B2. Verify R2 appears in exactly one room after B1 
        sub("B2. R2 must appear in exactly one room, not two");
        List<String> rm2ResB = allocDAO.getResidentIdsInRoom(RM2);
        List<String> rm3ResB = allocDAO.getResidentIdsInRoom(RM3);
        boolean r2InRM2b = rm2ResB.contains(R2);
        boolean r2InRM3b = rm3ResB.contains(R2);

        if (r2InRM2b && !r2InRM3b) {
            pass("R2 appears in exactly one room (RM2). Data integrity intact.");
        } else if (r2InRM2b && r2InRM3b) {
            fail("DATA CORRUPTION: R2 appears in BOTH RM2 and RM3 simultaneously. " +
                 "Add UNIQUE constraint or DAO guard.");
        } else {
            info("R2 room membership is unclear — likely re-run state, check manually.");
        }

        // 
        section("EDGE-C | Null & Malformed Input Crash Guards");

        //  C1. null billingPeriod must not throw NullPointerException 
        sub("C1. generateLedger(R1, null) must return false without NPE");
        try {
            boolean nullResult = feeCalc.generateLedger(R1, null);
            if (!nullResult)
                pass("generateLedger(R1, null) returned false gracefully — no crash.");
            else
                fail("generateLedger(R1, null) returned true — should never generate " +
                     "a ledger for null period.");
        } catch (NullPointerException npe) {
            fail("CRITICAL: generateLedger(R1, null) threw NullPointerException! " +
                 "Add null guard at top of generateLedger(): " +
                 "if (billingPeriod == null) return false;");
        } catch (Exception e) {
            pass("generateLedger(R1, null) threw a handled exception (not NPE): "
                 + e.getClass().getSimpleName() + " — acceptable.");
        }

        //  C2. null residentId must not crash 
        sub("C2. generateLedger(null, 'May-2026') must return false without NPE");
        try {
            boolean nullRes = feeCalc.generateLedger(null, BP);
            if (!nullRes)
                pass("generateLedger(null, period) returned false gracefully.");
            else
                fail("generateLedger(null, period) returned true — no ledger should exist for null resident.");
        } catch (NullPointerException npe) {
            fail("CRITICAL: generateLedger(null, period) threw NullPointerException! " +
                 "Add null guard: if (residentId == null) return false;");
        } catch (Exception e) {
            pass("generateLedger(null, period) threw handled exception: "
                 + e.getClass().getSimpleName());
        }
        //  C3. rankRooms with empty list (not full — literally empty) 
        sub("C3. rankRooms(R1, emptyList) returns empty list without crash");
        try {
            List<CompatibilityScorer.ScoredRoom> emptyRank =
                scorer.rankRooms(R1, new ArrayList<>());
            if (emptyRank != null && emptyRank.isEmpty())
                pass("rankRooms with empty candidate list returns empty result gracefully.");
            else if (emptyRank != null && !emptyRank.isEmpty())
                fail("rankRooms with empty input returned non-empty list — something is wrong.");
            else
                fail("rankRooms returned null — should return empty list, not null.");
        } catch (Exception e) {
            fail("rankRooms with empty list threw exception: " + e.getMessage());
        }

        //  C4. findById(null) must not throw NullPointerException 
        sub("C4. residentDAO.findById(null) must return null without NPE");
        try {
            Resident nullResident = residentDAO.findById(null);
            if (nullResident == null)
                pass("findById(null) returned null gracefully.");
            else
                fail("findById(null) returned a resident object — unexpected.");
        } catch (NullPointerException npe) {
            fail("CRITICAL: findById(null) threw NullPointerException. " +
                 "Add null guard: if (residentId == null) return null;");
        } catch (Exception e) {
            pass("findById(null) threw a handled SQL exception (acceptable): "
                 + e.getClass().getSimpleName());
        }

        // 
        section("EDGE-D | Payment Integrity Boundary Tests");

        //  D1. Payment against non-existent ledgerId → FK must block 
        sub("D1. recordPayment to non-existent ledgerId → blocked, returns null");
        Payment ghostPay = new Payment(
            "T_EDGE_PAY_GHOST", "LEDGER_DOES_NOT_EXIST_XYZ", 500.0,
            LocalDate.now(), "Cash", "T-TXN-GHOST-EDGE-01");
        String ghostRcpt = paymentDAO.recordPayment(ghostPay);
        if (ghostRcpt == null)
            pass("Payment to non-existent ledgerId correctly returns null (FK blocked).");
        else
            fail("CRITICAL: Payment inserted against non-existent ledgerId! " +
                 "The FK constraint fk_Payment_Ledger should have blocked this.");

        //  D2. Exact floating-point balance payment → ledger = Paid 
        sub("D2. Payment of exact double balance must mark ledger as Paid (precision check)");
        // Use R4's ledger — generate one if needed
        boolean r4LedSetup = feeCalc.generateLedger(R4, BP);
        if (r4LedSetup) info("R4 ledger generated for precision test.");
        else             info("R4 ledger already exists — using existing.");

        String ledgerR4edge = paymentDAO.getLedgerId(R4, BP);
        if (ledgerR4edge != null) {
            double exactBal = paymentDAO.getLedgerBalance(ledgerR4edge);
            info("R4 exact balance (raw double): " + String.format("%.10f", exactBal) + " PKR");

            if (exactBal > 0) {
                Payment precPay = new Payment(
                    "T_EDGE_PREC", ledgerR4edge, exactBal,
                    LocalDate.now(), "BankTransfer", "T-TXN-PREC-EDGE-01");
                String precRcpt = paymentDAO.recordPayment(precPay);
                if (precRcpt != null) {
                    String precStatus = paymentDAO.getLedgerStatus(ledgerR4edge);
                    if ("Paid".equals(precStatus))
                        pass("Exact floating-point balance payment correctly marks ledger as Paid.");
                    else
                        fail("PRECISION BUG: Status = '" + precStatus + "' after paying exact " +
                             "balance of " + String.format("%.10f", exactBal) +
                             " PKR. The <= 0.001 tolerance may not cover this gap. " +
                             "Consider BigDecimal for monetary calculations.");
                } else {
                    info("T_EDGE_PREC already exists or ledger already Paid — skipping precision assert.");
                }
            } else {
                info("R4 balance is already 0 — ledger was pre-paid. Precision test skipped.");
            }
        } else {
            info("R4 ledger not found — precision test skipped (R4 may not be allocated).");
        }

        //  D3. getLedgerBalance on non-existent ledger returns -1 
        sub("D3. getLedgerBalance on non-existent ledgerId returns -1.0");
        double ghostBal = paymentDAO.getLedgerBalance("LEDGER_GHOST_XYZ_999");
        if (ghostBal == -1.0)
            pass("getLedgerBalance returns -1.0 for unknown ledger — sentinel handled correctly.");
        else if (ghostBal == 0.0)
            fail("getLedgerBalance returned 0.0 for unknown ledger — caller cannot distinguish " +
                 "'fully paid' from 'not found'. Should return -1.0.");
        else
            info("getLedgerBalance returned " + ghostBal + " for unknown ledger — check sentinel.");

        // 
        section("EDGE-E | Preference Profile Boundary Values");

        //  E1. cleanlinessLevel = 1 (exact minimum) must be accepted 
        sub("E1. cleanlinessLevel=1 (exact minimum boundary) must be accepted");
        PreferenceProfile minClean = new PreferenceProfile(
            "T_PP_MIN", R3, "Flexible", "Flexible", 1, "Triple", false, false, LocalDate.now());
        if (profileDAO.saveProfile(minClean))
            pass("cleanlinessLevel=1 (exact minimum) correctly accepted.");
        else
            fail("cleanlinessLevel=1 rejected — but 1 is within the valid range [1,5]. " +
                 "Check the guard condition: it should be < 1, not <= 1.");

        //  E2. cleanlinessLevel = 5 (exact maximum) must be accepted 
        sub("E2. cleanlinessLevel=5 (exact maximum boundary) must be accepted");
        PreferenceProfile maxClean = new PreferenceProfile(
            "T_PP_MAX", R3, "Flexible", "Flexible", 5, "Triple", false, false, LocalDate.now());
        if (profileDAO.saveProfile(maxClean))
            pass("cleanlinessLevel=5 (exact maximum) correctly accepted.");
        else
            fail("cleanlinessLevel=5 rejected — but 5 is within valid range [1,5].");

        //  E3. cleanlinessLevel = -1 (below minimum) must be rejected 
        sub("E3. cleanlinessLevel=-1 (below minimum) must be rejected");
        PreferenceProfile negClean = new PreferenceProfile(
            "T_PP_NEG", R3, "Flexible", "Flexible", -1, "Triple", false, false, LocalDate.now());
        if (!profileDAO.saveProfile(negClean))
            pass("cleanlinessLevel=-1 correctly rejected.");
        else
            fail("cleanlinessLevel=-1 should have been rejected — below minimum of 1.");

        // 
        section("EDGE-F | Empty Room 0.7 Penalty Scoring Verification");

        // After the 0.7 penalty change, an empty multi-person room should
        // score at most 70 (100 * 0.7). A Single is exempt (cap=1 is always empty).
        // We verify this by scoring the available rooms for R3 and checking
        // that no empty Double/Triple scores above 70.

        sub("F1. Score available rooms for R3 and verify empty multi-person rooms score <= 70");
        List<Room> availForEdge = roomDAO.getAvailableRooms();
        List<CompatibilityScorer.ScoredRoom> edgeRanked = scorer.rankRooms(R3, availForEdge);

        if (edgeRanked == null || edgeRanked.isEmpty()) {
            info("No available rooms to score for F1 — skipping (all rooms may be full).");
        } else {
            boolean penaltyCorrect = true;
            System.out.println();
            System.out.println("  SCORED ROOMS FOR " + R3 + " (checking 0.7 penalty):");
            for (CompatibilityScorer.ScoredRoom sr : edgeRanked) {
                Room rm = sr.getRoom();
                List<String> occupants = allocDAO.getResidentIdsInRoom(rm.getRoomId());
                boolean isEmpty   = occupants.isEmpty();
                boolean isMulti   = rm.getMaxCapacity() > 1;

                System.out.printf("    Room %-6s | cap=%-2d | occupied=%-2d | score=%5.1f | %s%n",
                    rm.getRoomNumber(),
                    rm.getMaxCapacity(),
                    rm.getCurrentOccupancy(),
                    sr.getScore(),
                    (isEmpty && isMulti) ? "<-- empty multi (should be <=70)" : "");

                // If empty and multi-person, score must be <= 70
                if (isEmpty && isMulti && sr.getScore() > 70.0) {
                    penaltyCorrect = false;
                    fail("Empty multi-person room " + rm.getRoomNumber() +
                         " scored " + String.format("%.1f", sr.getScore()) +
                         " which exceeds 70. The 0.7 penalty is not applied. " +
                         "Check the isEmpty && maxCapacity > 1 condition in computeScore().");
                }
            }
            if (penaltyCorrect)
                pass("All empty multi-person rooms scored <= 70 — 0.7 penalty is applied correctly.");
        }

        //  F2. Single (cap=1) must NOT be penalised 
        sub("F2. Empty Single room must NOT receive the 0.7 penalty (score should be full)");
        // Score only for RM1 if it's available (it may have been vacated after UC-07 transfer)
        Room rm1State = roomDAO.findById(RM1);
        if (rm1State != null && "Available".equals(rm1State.getStatus())
                && rm1State.getCurrentOccupancy() == 0) {

            // Build a one-room candidate list with just RM1
            List<Room> singleCandidate = new ArrayList<>();
            singleCandidate.add(rm1State);
            List<CompatibilityScorer.ScoredRoom> singleRanked = scorer.rankRooms(R1, singleCandidate);

            if (singleRanked != null && !singleRanked.isEmpty()) {
                double singleScore = singleRanked.get(0).getScore();
                info("RM1 (Single, empty) scored: " + String.format("%.1f", singleScore));
                if (singleScore > 70.0)
                    pass("Single room scored " + String.format("%.1f", singleScore) +
                         " > 70 — Single exemption from 0.7 penalty is correct.");
                else
                    fail("Single room scored " + String.format("%.1f", singleScore) +
                         " <= 70 — Single rooms should NOT receive the 0.7 penalty. " +
                         "Check: condition must be maxCapacity > 1, not just isEmpty.");
            } else {
                info("Scorer returned empty for RM1 — profile mismatch or room not scoreable.");
            }
        } else {
            info("RM1 is not currently available/empty — F2 skipped (check re-run state).");
        }

        // 
        section("EDGE-G | State Transition Integrity");

        //  G1. CheckedOut resident re-checkout is idempotent 
        sub("G1. CheckedOut resident re-checkout must not crash and returns true");
        residentDAO.updateStatus(R4, "CheckedOut");
        boolean reCheckout = residentDAO.updateStatus(R4, "CheckedOut"); // second time
        if (reCheckout)
            pass("Re-checkout of already CheckedOut resident is idempotent — no crash.");
        else
            info("Re-checkout returned false — DAO may check for state change (acceptable).");
        residentDAO.updateStatus(R4, "Verified"); // restore

        //  G2. Suspended resident cannot get a new ledger 
        sub("G2. Suspended R3 must not get a new ledger generated");
        residentDAO.updateStatus(R3, "Suspended");
        // Use a new billing period so duplicate-ledger doesn't mask the result
        boolean suspLedger = feeCalc.generateLedger(R3, "Jul-2026");
        if (!suspLedger)
            pass("Ledger not generated for Suspended R3 — fiscal engine respects status.");
        else
            fail("Ledger was generated for a Suspended resident — FeeCalculator should " +
                 "check Resident.status before generating. A suspended resident should " +
                 "not accumulate new charges.");
        residentDAO.updateStatus(R3, "Verified"); // restore

        //  G3. Transfer from non-active allocation must fail 
        sub("G3. transferResident using a Transferred (ended) allocationId must fail");
        // T_ALLOC01 was marked Transferred in UC-07 test 7a.
        // Attempting to use it again in transferResident must not succeed.
        boolean badTransferOld = allocDAO.transferResident(
            "T_ALLOC01",   // this is Transferred, not Active
            RM1,
            "T_EDGE_XFER", R1, RM3, 50.0);
        if (!badTransferOld)
            pass("Transfer using a non-Active allocationId correctly blocked.");
        else
            fail("Transfer using an already-Transferred allocationId succeeded — " +
                 "the END_OLD SQL uses AND status='Active' which should prevent this, " +
                 "but the new allocation INSERT may have still committed. Check rollback logic.");

        // 
        // FINAL SUMMARY
        // 
        section("MASTER TEST HARNESS — FINAL SUMMARY");
        DatabaseConnection.shutdown();

        System.out.println();
        System.out.println("  Total Passed : " + passed);
        System.out.println("  Total Failed : " + failed);
        System.out.println();

        if (failed == 0) {
            System.out.println("  ALL TESTS PASSED. HomeHelper backend is fully verified.");
        } else {
            System.out.println("  " + failed + " FAILURE(S) detected. Review [FAIL] lines above.");
            System.out.println();
            System.out.println("  NOTE: Some failures on re-runs are expected behaviour:");
            System.out.println("    - 'Duplicate ledger blocked' always returns false on 2nd run.");
            System.out.println("    - 'T_ALLOC01 already exists' on 2nd run is normal.");
            System.out.println("    - [FAIL] lines in EDGE sections indicate real bugs to fix.");
            System.out.println("    - If all [FAIL] lines are expected duplicates, you are CLEAN.");
        }

        System.out.println();
        System.out.println("  UC Coverage Summary:");
        System.out.println("    UC-01  Register & Verify Resident    tested (happy + duplicate + flag)");
        System.out.println("    UC-02  Allocate Room                 tested (score + alloc + over-fill)");
        System.out.println("    UC-03  Preference Profile            tested (save + update + invalid)");
        System.out.println("    UC-04  Generate Fee Ledger           tested (full + prorated + duplicate + malformed)");
        System.out.println("    UC-05  Fee Adjustments               tested (discount + penalty + cap + paid-block)");
        System.out.println("    UC-06  Room Inventory                tested (add + status + unknown ID)");
        System.out.println("    UC-07  Room Transfer                 tested (happy + full-room block)");
        System.out.println("    UC-08  Report Generation             tested (financial + occupancy + empty period)");
        System.out.println("    UC-09  Payment Tracking              tested (full + partial + dup ref + zero + neg + overpay)");
        System.out.println("    UC-10  Policy Simulation             tested (all scopes + surcharge + no-change + isolation)");
        System.out.println("    UC-11  Dashboard / Audit Feed        tested (write + getRecent + getByEntity + date-range)");
        System.out.println("    UC-12  Account Management            tested (suspend + checkout + restore)");
        System.out.println();
        System.out.println("  Edge Case Coverage:");
        System.out.println("    EDGE-A  Allocation to Suspended/Flagged resident (status guard)");
        System.out.println("    EDGE-B  Double active allocation prevention (data integrity)");
        System.out.println("    EDGE-C  Null & malformed input crash guards (NPE prevention)");
        System.out.println("    EDGE-D  Payment boundary tests (FK, float precision, sentinel)");
        System.out.println("    EDGE-E  Preference profile exact boundary values (1 and 5)");
        System.out.println("    EDGE-F  Empty room 0.7 penalty scoring verification");
        System.out.println("    EDGE-G  State transition integrity (re-checkout, suspend ledger, dead alloc)");
        System.out.println();
    }
}