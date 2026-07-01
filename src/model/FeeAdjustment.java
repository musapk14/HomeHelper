package model;
import java.time.LocalDate;
public class FeeAdjustment extends Entity {
    private String    adjustmentId;
    private String    ledgerId;
    private String    adjustmentType;   // 'Discount','Penalty','Scholarship'
    private String    reason;
    private double    amount;           // positive = penalty, negative = discount
    private LocalDate appliedDate;
    private String    appliedBy;        // Admin residentId or admin name
    public FeeAdjustment() {}
    public FeeAdjustment(String adjustmentId, String ledgerId,
                         String adjustmentType, String reason,
                         double amount, LocalDate appliedDate, String appliedBy) {
        this.adjustmentId   = adjustmentId;
        this.ledgerId       = ledgerId;
        this.adjustmentType = adjustmentType;
        this.reason         = reason;
        this.amount         = amount;
        this.appliedDate    = appliedDate;
        this.appliedBy      = appliedBy;
    }
     @Override public String getId() { return adjustmentId; }
    // Getters
    public String    getAdjustmentId()   { return adjustmentId;   }
    public String    getLedgerId()       { return ledgerId;       }
    public String    getAdjustmentType() { return adjustmentType; }
    public String    getReason()         { return reason;         }
    public double    getAmount()         { return amount;         }
    public LocalDate getAppliedDate()    { return appliedDate;    }
    public String    getAppliedBy()      { return appliedBy;      }
    // Setters
    public void setAdjustmentId(String adjustmentId)     { this.adjustmentId   = adjustmentId;   }
    public void setLedgerId(String ledgerId)             { this.ledgerId       = ledgerId;       }
    public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    public void setReason(String reason)                 { this.reason         = reason;         }
    public void setAmount(double amount)                 { this.amount         = amount;         }
    public void setAppliedDate(LocalDate appliedDate)    { this.appliedDate    = appliedDate;    }
    public void setAppliedBy(String appliedBy)           { this.appliedBy      = appliedBy;      }
    // Utility
    @Override
    public String toString() {
        return "FeeAdjustment{"
             + "adjustmentId='"  + adjustmentId   + '\''
             + ", ledgerId='"    + ledgerId        + '\''
             + ", type='"        + adjustmentType  + '\''
             + ", reason='"      + reason          + '\''
             + ", amount="       + amount
             + ", appliedDate="  + appliedDate
             + ", appliedBy='"   + appliedBy       + '\''
             + '}';
    }
}
