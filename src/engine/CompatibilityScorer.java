package engine;

import dao.PreferenceProfileDAO;
import dao.RoomAllocationDAO;
import model.PreferenceProfile;
import model.Room;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
//compatibility calculator matching residents preferences with thr room and generating a score
public class CompatibilityScorer {
    private static final double WEIGHT_ROOM_TYPE = 35.0;
    private static final double WEIGHT_SLEEP = 25.0;
    private static final double WEIGHT_PERSONALITY = 20.0;
    private static final double WEIGHT_STUDY = 18.0;
    private static final double WEIGHT_CLEANLINESS = 16.0;
    private static final double WEIGHT_AC = 10.0;
    private static final double WEIGHT_FOOD = 8.0;

    private final PreferenceProfileDAO profileDAO;
    private final RoomAllocationDAO allocationDAO;

    public CompatibilityScorer() {
        this.profileDAO = new PreferenceProfileDAO();
        this.allocationDAO = new RoomAllocationDAO();
    }

    public List<ScoredRoom> rankRooms(String residentId, List<Room> availableRooms) {
        List<ScoredRoom> results = new ArrayList<>();
        if (residentId == null || residentId.isBlank() || availableRooms == null || availableRooms.isEmpty()) {
            return results;
        }

        PreferenceProfile incoming = profileDAO.findByResidentId(residentId);
        if (incoming == null) {
            System.err.println("[Scorer] No preference profile found for: " + residentId);
            return results;
        }

        for (Room room : availableRooms) {
            if (room == null || !room.hasVacancy()) {
                continue;
            }
            ScoredRoom scored = computeRoomScore(incoming, room);
            results.add(scored);
            System.out.printf("[Scorer] Room %-6s -> total %.1f | avg %.1f | after move %d%n",
                room.getRoomNumber(), scored.getScore(), scored.getAverageScore(), scored.getResultingOccupancy());
        }

        results.sort(Comparator
            .comparingDouble(ScoredRoom::getScore).reversed()
            .thenComparingDouble(ScoredRoom::getAverageScore).reversed()
            .thenComparing(sr -> sr.getRoom().getRoomNumber()));

        return results;
    }
    private ScoredRoom computeRoomScore(PreferenceProfile incoming, Room room) {
        List<PreferenceProfile> group = new ArrayList<>();
        group.add(incoming);

        for (String roommateId : allocationDAO.getResidentIdsInRoom(room.getRoomId())) {
            PreferenceProfile roommate = profileDAO.findByResidentId(roommateId);
            if (roommate != null) {
                group.add(roommate);
            }
        }

        double total = 0.0;
        for (PreferenceProfile resident : group) {
            total += individualScore(resident, room, group);
        }

        double average = group.isEmpty() ? 0.0 : total / group.size();
        return new ScoredRoom(room, total, average, group.size());
    }

    private double individualScore(PreferenceProfile resident, Room room, List<PreferenceProfile> group) {
        double score = 0.0;

        if (resident.getRoomTypePreference().equalsIgnoreCase(room.getType())) {
            score += WEIGHT_ROOM_TYPE;
        }
        if (resident.isAcPreference() == room.isHasAC()) {
            score += WEIGHT_AC;
        }
        if (resident.isFoodPreference() == room.isHasFood()) {
            score += WEIGHT_FOOD;
        }
        List<PreferenceProfile> roommates = group.stream()
            .filter(profile -> !profile.getResidentId().equals(resident.getResidentId()))
            .toList();

        if (roommates.isEmpty()) {
            return score + WEIGHT_SLEEP + WEIGHT_STUDY + WEIGHT_PERSONALITY + WEIGHT_CLEANLINESS;
        }

        double sleepMatches = 0.0;
        double studyMatches = 0.0;
        double personalityMatches = 0.0;
        double cleanlinessCompatibility = 0.0;

        for (PreferenceProfile roommate : roommates) {
            sleepMatches += compatibilityValue(schedulesCompatible(
                resident.getSleepSchedule(), roommate.getSleepSchedule()));
            studyMatches += compatibilityValue(habitsCompatible(
                resident.getStudyHabits(), roommate.getStudyHabits()));
            personalityMatches += personalityCompatibility(
                resident.getPersonalityType(), roommate.getPersonalityType());
            cleanlinessCompatibility += cleanlinessCompatibility(
                resident.getCleanlinessLevel(), roommate.getCleanlinessLevel());
        }

        score += WEIGHT_SLEEP * (sleepMatches / roommates.size());
        score += WEIGHT_STUDY * (studyMatches / roommates.size());
        score += WEIGHT_PERSONALITY * (personalityMatches / roommates.size());
        score += WEIGHT_CLEANLINESS * (cleanlinessCompatibility / roommates.size());

        return score;
    }

    private boolean schedulesCompatible(String s1, String s2) {
        if (s1.equalsIgnoreCase("Flexible") || s2.equalsIgnoreCase("Flexible")) {
            return true;
        }
        return s1.equalsIgnoreCase(s2);
    }

    private boolean habitsCompatible(String h1, String h2) {
        if (h1.equalsIgnoreCase("Flexible") || h2.equalsIgnoreCase("Flexible")) {
            return true;
        }
        return h1.equalsIgnoreCase(h2);
    }

    private double compatibilityValue(boolean compatible) {
        return compatible ? 1.0 : 0.35;
    }

    private double cleanlinessCompatibility(int c1, int c2) {
        int diff = Math.abs(c1 - c2);
        return switch (diff) {
            case 0 -> 1.0;
            case 1 -> 0.8;
            case 2 -> 0.5;
            case 3 -> 0.25;
            default -> 0.1;
        };
    }

    private double personalityCompatibility(String p1, String p2) {
        String left = PreferenceProfile.normalizePersonalityType(p1);
        String right = PreferenceProfile.normalizePersonalityType(p2);

        if (left.equals(right)) {
            return 1.0;
        }
        if (PreferenceProfile.PERSONALITY_AMBIVERT.equals(left)
                || PreferenceProfile.PERSONALITY_AMBIVERT.equals(right)) {
            return 0.85;
        }
        return 0.45;
    }

    public static class ScoredRoom {

        private final Room room;
        private final double score;
        private final double averageScore;
        private final int resultingOccupancy;

        public ScoredRoom(Room room, double score, double averageScore, int resultingOccupancy) {
            this.room = room;
            this.score = score;
            this.averageScore = averageScore;
            this.resultingOccupancy = resultingOccupancy;
        }

        public Room getRoom() { return room; }
        public double getScore() { return score; }
        public double getAverageScore() { return averageScore; }
        public int getResultingOccupancy() { return resultingOccupancy; }
    }
}
