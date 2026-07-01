package engine;

/**
 * Reportable – contract for any class that can produce a report.
 * Implemented by ReportGenerator (UC-08).
 */
public interface Reportable {

    /**
     * Returns a one-line human-readable summary of the last report
     * generated (type + outcome). Suitable for console/UI preview.
     */
    String getSummary();
    boolean getReport(String reportType, String param, String performedBy);
}