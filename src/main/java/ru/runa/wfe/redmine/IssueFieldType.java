package ru.runa.wfe.redmine;

public enum IssueFieldType {
    ID("id"),
    SUBJECT("название"),
    DESCRIPTION("описание"),
    TRACKER("трекер"),
    STATUS("статус"),
    ASSIGNEE("назначено"),
    DONE_RATIO("процент выполнения"),
    ESTIMATED("оценка трудозатрат"),
    DUE_DATE("срок реализации"),
    SPENT_HOURS("трудоемкость");

    private String varName;

    private IssueFieldType(String varName) {
        this.varName = varName;
    }

    public String getVarName() {
        return varName;
    }
}
