package model;

import java.time.LocalDate;
public class Resident extends Entity {
    private String    residentId;
    private String    name;
    private String    email;
    private String    gender;
    private String    status;
    private LocalDate enrollmentDate;
    // Constructors
    public Resident() {}
    public Resident(String residentId, String name, String email,
                    String gender, LocalDate enrollmentDate) {
        this.residentId     = residentId;
        this.name           = name;
        this.email          = email;
        this.gender         = gender;
        this.status         = "Pending";          // UC-01: always starts as Pending
        this.enrollmentDate = enrollmentDate;
    }
    public Resident(String residentId, String name, String email,
                    String gender, String status, LocalDate enrollmentDate) {
        this.residentId     = residentId;
        this.name           = name;
        this.email          = email;
        this.gender         = gender;
        this.status         = status;
        this.enrollmentDate = enrollmentDate;
    }
    // Getters
    public String getResidentId() {
        return residentId;
    }
    @Override public String getId() { return residentId; }
    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getGender() {
        return gender;
    }

    public String getStatus() {
        return status;
    }

    public LocalDate getEnrollmentDate() {
        return enrollmentDate;
    }
    // Setters
    public void setResidentId(String residentId) {
        this.residentId = residentId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setEnrollmentDate(LocalDate enrollmentDate) {
        this.enrollmentDate = enrollmentDate;
    }
    // Utility
    @Override
    public String toString() {
        return "Resident{"
             + "residentId='"    + residentId     + '\''
             + ", name='"        + name           + '\''
             + ", email='"       + email          + '\''
             + ", gender='"      + gender         + '\''
             + ", status='"      + status         + '\''
             + ", enrollmentDate=" + enrollmentDate
             + '}';
    }
}
