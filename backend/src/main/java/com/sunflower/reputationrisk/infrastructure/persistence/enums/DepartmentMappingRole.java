package com.sunflower.reputationrisk.infrastructure.persistence.enums;

public enum DepartmentMappingRole implements CodeDisplayEnum {
    PRIMARY("PRIMARY", "主责"),
    ASSIST("ASSIST", "协同"),
    CONDITIONAL("CONDITIONAL", "条件协同"),
    CC("CC", "抄送");

    private final String code;
    private final String displayName;

    DepartmentMappingRole(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
}
