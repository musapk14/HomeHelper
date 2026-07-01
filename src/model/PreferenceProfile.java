package model;
import java.time.LocalDate;
public class PreferenceProfile {

    public static final String PERSONALITY_INTROVERT = "Introvert";
    public static final String PERSONALITY_EXTROVERT = "Extrovert";
    public static final String PERSONALITY_AMBIVERT = "Ambivert";

    private String profileId;
    private String residentId;
    private String sleepSchedule;
    private String studyHabits;
    private int cleanlinessLevel;
    private String roomTypePreference;
    private boolean acPreference;
    private boolean foodPreference;
    private String personalityType;
    private LocalDate lastUpdated;

    public PreferenceProfile() {}

    public PreferenceProfile(String profileId, String residentId,
                             String sleepSchedule, String studyHabits,
                             int cleanlinessLevel, String roomTypePreference,
                             boolean acPreference, boolean foodPreference,
                             LocalDate lastUpdated) {
        this(profileId, residentId, sleepSchedule, studyHabits, cleanlinessLevel,
            roomTypePreference, acPreference, foodPreference, PERSONALITY_AMBIVERT, lastUpdated);
    }

    public PreferenceProfile(String profileId, String residentId,
                             String sleepSchedule, String studyHabits,
                             int cleanlinessLevel, String roomTypePreference,
                             boolean acPreference, boolean foodPreference,
                             String personalityType, LocalDate lastUpdated) {
        this.profileId = profileId;
        this.residentId = residentId;
        this.sleepSchedule = sleepSchedule;
        this.studyHabits = studyHabits;
        this.cleanlinessLevel = cleanlinessLevel;
        this.roomTypePreference = roomTypePreference;
        this.acPreference = acPreference;
        this.foodPreference = foodPreference;
        this.personalityType = normalizePersonalityType(personalityType);
        this.lastUpdated = lastUpdated;
    }

    public static String normalizePersonalityType(String personalityType) {
        if (personalityType == null || personalityType.isBlank()) {
            return PERSONALITY_AMBIVERT;
        }
        return switch (personalityType.trim().toLowerCase()) {
            case "introvert" -> PERSONALITY_INTROVERT;
            case "extrovert" -> PERSONALITY_EXTROVERT;
            case "ambivert" -> PERSONALITY_AMBIVERT;
            default -> PERSONALITY_AMBIVERT;
        };
    }

    public String getProfileId() { return profileId; }
    public String getResidentId() { return residentId; }
    public String getSleepSchedule() { return sleepSchedule; }
    public String getStudyHabits() { return studyHabits; }
    public int getCleanlinessLevel() { return cleanlinessLevel; }
    public String getRoomTypePreference() { return roomTypePreference; }
    public boolean isAcPreference() { return acPreference; }
    public boolean isFoodPreference() { return foodPreference; }
    public String getPersonalityType() { return personalityType; }
    public LocalDate getLastUpdated() { return lastUpdated; }

    public void setProfileId(String profileId) { this.profileId = profileId; }
    public void setResidentId(String residentId) { this.residentId = residentId; }
    public void setSleepSchedule(String sleepSchedule) { this.sleepSchedule = sleepSchedule; }
    public void setStudyHabits(String studyHabits) { this.studyHabits = studyHabits; }
    public void setCleanlinessLevel(int cleanlinessLevel) { this.cleanlinessLevel = cleanlinessLevel; }
    public void setRoomTypePreference(String roomTypePreference) { this.roomTypePreference = roomTypePreference; }
    public void setAcPreference(boolean acPreference) { this.acPreference = acPreference; }
    public void setFoodPreference(boolean foodPreference) { this.foodPreference = foodPreference; }
    public void setPersonalityType(String personalityType) {
        this.personalityType = normalizePersonalityType(personalityType);
    }
    public void setLastUpdated(LocalDate lastUpdated) { this.lastUpdated = lastUpdated; }

    @Override
    public String toString() {
        return "PreferenceProfile{"
            + "profileId='" + profileId + '\''
            + ", residentId='" + residentId + '\''
            + ", sleep='" + sleepSchedule + '\''
            + ", study='" + studyHabits + '\''
            + ", cleanliness=" + cleanlinessLevel
            + ", roomType='" + roomTypePreference + '\''
            + ", AC=" + acPreference
            + ", food=" + foodPreference
            + ", personality='" + personalityType + '\''
            + ", lastUpdated=" + lastUpdated
            + '}';
    }
}
