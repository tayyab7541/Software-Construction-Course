
package scr.View;

import java.sql.Timestamp;

public class AssignmentItem {

    int assignmentId;
    String title;
    String instructions;
    Timestamp deadline;
    String allowedTypes;
    double maxFileSizeMB;
    boolean allowLate;

    public AssignmentItem(int assignmentId, String title,
                          String instructions, Timestamp deadline,
                          String allowedTypes, double maxFileSizeMB,
                          boolean allowLate) {

        this.assignmentId = assignmentId;
        this.title = title;
        this.instructions = instructions;
        this.deadline = deadline;
        this.allowedTypes = allowedTypes;
        this.maxFileSizeMB = maxFileSizeMB;
        this.allowLate = allowLate;
    }

    public int getAssignmentId() {
        return assignmentId;
    }

    public String getInstructions() {
        return instructions;
    }

    public Timestamp getDeadline() {
        return deadline;
    }

    public String getAllowedTypes() {
        return allowedTypes;
    }

    public double getMaxFileSizeMB() {
        return maxFileSizeMB;
    }

    public boolean isAllowLate() {
        return allowLate;
    }

    @Override
    public String toString() {
        return title;
    }
}
