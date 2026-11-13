package optima.model;

public class Designation {
    private String designationId;
    private String title;
    private String grade;
    private String status = "Active";
    private String departmentId;

    public Designation(String designationId, String title) {
        this.designationId = designationId;
        this.title = title;
    }

    @Override
    public String toString() {
        return grade == null ? title : title + " (" + grade + ")";
    }

    public String getDesignationId() { return designationId; } public void setDesignationId(String v) { this.designationId = v; }
    public String getTitle() { return title; } public void setTitle(String v) { this.title = v; }
    public String getGrade() { return grade; } public void setGrade(String v) { this.grade = v; }
    public String getStatus() { return status; } public void setStatus(String v) { this.status = v; }
    public String getDepartmentId() { return departmentId; } public void setDepartmentId(String v) { this.departmentId = v; }
}
