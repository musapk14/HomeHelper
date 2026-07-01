package model;

import java.time.LocalDate;

/**
 * Payment – Domain Model
 *
 * Maps directly to the Payment table in semester_project.
 * One payment record per transaction against a FeeLedger.
 *
 * method valid values : 'Cash', 'BankTransfer', 'Online'
 * referenceNumber     : must be unique across all payments (UC-09 extension)
 */
public class Payment extends Entity {

   
    // Fields — mirror the Payment table columns exactly
   
    private String    paymentId;
    private String    ledgerId;
    private double    amount;
    private LocalDate paymentDate;
    private String    method;
    private String    referenceNumber;
    // Constructors
    public Payment() {}
    /** Full constructor used when record a new payment (UC-09). */
    public Payment(String paymentId, String ledgerId, double amount,
                   LocalDate paymentDate, String method, String referenceNumber) {
        this.paymentId       = paymentId;
        this.ledgerId        = ledgerId;
        this.amount          = amount;
        this.paymentDate     = paymentDate;
        this.method          = method;
        this.referenceNumber = referenceNumber;
    }
    @Override public String getId() { return paymentId; }
    // Getters
    public String    getPaymentId()       { return paymentId;       }
    public String    getLedgerId()        { return ledgerId;        }
    public double    getAmount()          { return amount;          }
    public LocalDate getPaymentDate()     { return paymentDate;     }
    public String    getMethod()          { return method;          }
    public String    getReferenceNumber() { return referenceNumber; }
    // Setters
    public void setPaymentId(String paymentId)             { this.paymentId       = paymentId;       }
    public void setLedgerId(String ledgerId)               { this.ledgerId        = ledgerId;        }
    public void setAmount(double amount)                   { this.amount          = amount;          }
    public void setPaymentDate(LocalDate paymentDate)      { this.paymentDate     = paymentDate;     }
    public void setMethod(String method)                   { this.method          = method;          }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    // Utility
    @Override
    public String toString() {
        return "Payment{"
             + "paymentId='"       + paymentId       + '\''
             + ", ledgerId='"      + ledgerId        + '\''
             + ", amount="         + amount
             + ", date="           + paymentDate
             + ", method='"        + method          + '\''
             + ", referenceNumber='" + referenceNumber + '\''
             + '}';
    }
}
