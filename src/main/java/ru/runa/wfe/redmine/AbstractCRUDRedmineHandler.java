package ru.runa.wfe.redmine;

import com.google.common.base.Strings;
import com.google.common.collect.Sets;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.RedmineManagerFactory;
import com.taskadapter.redmineapi.bean.Issue;
import com.taskadapter.redmineapi.bean.IssueFactory;
import com.taskadapter.redmineapi.bean.IssueStatus;
import com.taskadapter.redmineapi.bean.Project;
import com.taskadapter.redmineapi.bean.TrackerFactory;
import com.taskadapter.redmineapi.bean.User;
import java.util.Date;
import java.util.List;
import java.util.Set;
import ru.runa.wfe.commons.TypeConversionUtil;
import ru.runa.wfe.extension.handler.CommonParamBasedHandler;
import ru.runa.wfe.extension.handler.HandlerData;
import ru.runa.wfe.var.UserTypeMap;
import ru.runa.wfe.var.format.LongFormat;
import ru.runa.wfe.var.format.StringFormat;
import ru.runa.wfe.var.format.VariableFormat;

public abstract class AbstractCRUDRedmineHandler extends CommonParamBasedHandler {
    public static final String PARAM_USERNAME = "username";
    public static final String PARAM_PROJECTNAME = "project";
    public static final String PARAM_ISSUE = "issue";
    public static final String PARAM_NOTES = "notes";
    public static final String PARAM_ISSUE_FIELDS = "issueFields";
    public static final String PARAM_ID = "id";
    public static final String PARAM_FILES = "files";
    public static final String PARAM_COMMENT = "comment";
    public static final String PARAM_HOURS = "hours";
    public static final String PARAM_ACTIVITY_TYPE = "activityType";

    protected RedmineManager redmineManager;
    protected Project project;

    protected UserTypeMap issueMap;
    protected String redmineUser;
    protected String projectName;

    protected String redmineUri = RedmineProperties.getRedmineURL();
    protected String apiAccessKey = RedmineProperties.getRedmineApiKey();

    abstract protected void executeIssueAction(HandlerData handlerData) throws RedmineException;

    protected Integer intValue(Object data) {
        if (data == null) {
            return null;
        }
        return ((Long) data).intValue();
    }

    protected String getRedmineUser() {
        return redmineUser;
    }

    @Override
    protected void executeAction(HandlerData handlerData) throws Exception {
        redmineUser = handlerData.getInputParamValueNotNull(PARAM_USERNAME);
        projectName = handlerData.getInputParamValueNotNull(PARAM_PROJECTNAME);
        issueMap = handlerData.getInputParamValue(PARAM_ISSUE);

        redmineManager = RedmineManagerFactory.createWithApiKey(redmineUri, apiAccessKey);
        project = redmineManager.getProjectManager().getProjectByKey(projectName);

        executeIssueAction(handlerData);
    }

    protected Issue createIssue(UserTypeMap issueMap) throws RedmineException {
        Integer projectId = project.getId();
        Issue issue = IssueFactory.create(projectId, "");

        Set<IssueFieldType> fieldsToPoppulate = Sets.newHashSet();
        for (IssueFieldType fieldType : IssueFieldType.values()) {
            fieldsToPoppulate.add(fieldType);
        }

        poppulateIssue(issue, issueMap, fieldsToPoppulate);

        return issue;
    }

    protected Issue getIssueFromDB(UserTypeMap issueMap) throws RedmineException {
        Integer issueId = intValue(issueMap.get("id"));
        Issue issue = redmineManager.getIssueManager().getIssueById(issueId);
        return issue;
    }

    protected Integer getIssueId() {
        return intValue(issueMap.get("id"));
    }

    // TODO может быть удобнее напрямую использовать issue.getStorage?
    protected void poppulateIssue(Issue issue, UserTypeMap issueMap, Set<IssueFieldType> fieldsToPoppulate) throws RedmineException {
        if (fieldsToPoppulate.contains(IssueFieldType.SUBJECT)) {
            String varName = IssueFieldType.SUBJECT.getVarName();
            String value = (String) issueMap.get(varName);
            issue.setSubject(value);
        }

        if (fieldsToPoppulate.contains(IssueFieldType.DESCRIPTION)) {
            String varName = IssueFieldType.DESCRIPTION.getVarName();
            String value = (String) issueMap.get(varName);
            issue.setDescription(value);
        }

        if (fieldsToPoppulate.contains(IssueFieldType.TRACKER)) {
            String varName = IssueFieldType.TRACKER.getVarName();
            Integer value = intValue(issueMap.get(varName));
            issue.setTracker(TrackerFactory.create(value));
        }

        if (fieldsToPoppulate.contains(IssueFieldType.STATUS)) {
            String varName = IssueFieldType.STATUS.getVarName();

            VariableFormat format = issueMap.getAttributeValue(varName).getDefinition().getFormatNotNull();
            if (format instanceof LongFormat) {
                Integer value = intValue(issueMap.get(varName));
                issue.setStatusId(value);
            } else if (format instanceof StringFormat) {
                String statusName = (String) issueMap.get(varName);
                issue.setStatusName(statusName);
                Integer statusId = null;
                if (!Strings.isNullOrEmpty(statusName)) {
                    for (IssueStatus status : redmineManager.getIssueManager().getStatuses()) {

                        if (status.getName().equals(statusName)) {
                            statusId = status.getId();
                            break;
                        }
                    }
                    if (statusId == null) {
                        throw new RuntimeException(String.format("unknown IssueStatusName: %s", statusName));
                    }
                }
                issue.setStatusId(statusId);
            } else {
                throw new RuntimeException(String.format("unexpected format for status field: %s", format));
            }

        }

        if (fieldsToPoppulate.contains(IssueFieldType.DONE_RATIO)) {
            String varName = IssueFieldType.DONE_RATIO.getVarName();
            Integer value = intValue(issueMap.get(varName));
            issue.setDoneRatio(value);
        }

        if (fieldsToPoppulate.contains(IssueFieldType.ASSIGNEE)) {
            String varName = IssueFieldType.ASSIGNEE.getVarName();
            String value = (String) issueMap.get(varName);
            List<User> allUsers = redmineManager.getUserManager().getUsers();
            User selected = null;
            for (User user : allUsers) {
                if (user.getLogin().equals(value)) {
                    selected = user;
                    break;
                }
            }
            if (selected != null) {
                issue.setAssigneeId(selected.getId());
            } else {
                if (!Strings.isNullOrEmpty(value)) {
                    throw new RedmineException("no user found by username " + value);
                }
                issue.setAssigneeId(null);
            }
        }

        if (fieldsToPoppulate.contains(IssueFieldType.DUE_DATE)) {
            String varName = IssueFieldType.DUE_DATE.getVarName();
            issue.setDueDate(TypeConversionUtil.convertTo(Date.class, issueMap.get(varName)));
        }

        if (fieldsToPoppulate.contains(IssueFieldType.ESTIMATED)) {
            String varName = IssueFieldType.ESTIMATED.getVarName();
            issue.setEstimatedHours(TypeConversionUtil.convertTo(Float.class, issueMap.get(varName)));
        }
    }

    protected void poppulateIssueMap(Issue issue, UserTypeMap issueMap, Set<IssueFieldType> fieldsToPoppulate) throws RedmineException {
        if (fieldsToPoppulate.contains(IssueFieldType.SUBJECT)) {
            issueMap.put(IssueFieldType.SUBJECT.getVarName(), issue.getSubject());
        }

        if (fieldsToPoppulate.contains(IssueFieldType.DESCRIPTION)) {
            issueMap.put(IssueFieldType.DESCRIPTION.getVarName(), issue.getDescription());
        }

        if (fieldsToPoppulate.contains(IssueFieldType.TRACKER)) {
            issueMap.put(IssueFieldType.TRACKER.getVarName(), issue.getTracker().getId().longValue());
        }

        if (fieldsToPoppulate.contains(IssueFieldType.STATUS)) {
            String varName = IssueFieldType.STATUS.getVarName();
            VariableFormat format = issueMap.getAttributeValue(varName).getDefinition().getFormatNotNull();
            if (format instanceof LongFormat) {
                issueMap.put(varName, issue.getStatusId().longValue());
            } else if (format instanceof StringFormat) {
                issueMap.put(varName, issue.getStatusName());
            } else {
                throw new RuntimeException(String.format("unexpected format for status field: %s", format));
            }
        }

        if (fieldsToPoppulate.contains(IssueFieldType.DONE_RATIO)) {
            issueMap.put(IssueFieldType.DONE_RATIO.getVarName(), issue.getDoneRatio().longValue());
        }

        if (fieldsToPoppulate.contains(IssueFieldType.ASSIGNEE)) {
            String varName = IssueFieldType.ASSIGNEE.getVarName();
            String assigneeLogin = "";
            if (issue.getAssigneeId() != null) {
                User assigneeUser = redmineManager.getUserManager().getUserById(issue.getAssigneeId());
                assigneeLogin = assigneeUser.getLogin();
            }
            issueMap.put(varName, assigneeLogin);
        }

        if (fieldsToPoppulate.contains(IssueFieldType.DUE_DATE)) {
            String varName = IssueFieldType.DUE_DATE.getVarName();
            Date dueDate = issue.getDueDate();

            issueMap.put(varName, dueDate);
        }

        if (fieldsToPoppulate.contains(IssueFieldType.ESTIMATED)) {
            String varName = IssueFieldType.ESTIMATED.getVarName();
            Float estimated = issue.getEstimatedHours();

            issueMap.put(varName, estimated);
        }

        if (fieldsToPoppulate.contains(IssueFieldType.SPENT_HOURS)) {
            String varName = IssueFieldType.SPENT_HOURS.getVarName();
            Float spentHours = issue.getSpentHours();

            issueMap.put(varName, spentHours);
        }

    }
}
