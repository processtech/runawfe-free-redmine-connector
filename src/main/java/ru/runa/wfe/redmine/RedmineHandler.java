package ru.runa.wfe.redmine;

import com.google.common.base.Strings;
import com.google.common.base.Throwables;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.net.MediaType;
import com.taskadapter.redmineapi.AttachmentManager;
import com.taskadapter.redmineapi.Include;
import com.taskadapter.redmineapi.Params;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.RedmineManagerFactory;
import com.taskadapter.redmineapi.bean.Attachment;
import com.taskadapter.redmineapi.bean.CustomFieldDefinition;
import com.taskadapter.redmineapi.bean.CustomFieldFactory;
import com.taskadapter.redmineapi.bean.Issue;
import com.taskadapter.redmineapi.bean.IssueFactory;
import com.taskadapter.redmineapi.bean.IssuePriority;
import com.taskadapter.redmineapi.bean.IssueRelation;
import com.taskadapter.redmineapi.bean.IssueStatus;
import com.taskadapter.redmineapi.bean.Journal;
import com.taskadapter.redmineapi.bean.JournalDetail;
import com.taskadapter.redmineapi.bean.Project;
import com.taskadapter.redmineapi.bean.TimeEntry;
import com.taskadapter.redmineapi.bean.TimeEntryActivity;
import com.taskadapter.redmineapi.bean.TimeEntryFactory;
import com.taskadapter.redmineapi.bean.Tracker;
import com.taskadapter.redmineapi.bean.User;
import com.taskadapter.redmineapi.internal.ResultsWrapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.Format;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Stack;
import java.util.TreeMap;
import org.apache.commons.lang.NotImplementedException;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.runa.wfe.extension.handler.CommonParamBasedHandler;
import ru.runa.wfe.extension.handler.HandlerData;
import ru.runa.wfe.extension.handler.ParamDef;
import ru.runa.wfe.var.UserType;
import ru.runa.wfe.var.UserTypeMap;
import ru.runa.wfe.var.VariableDefinition;
import ru.runa.wfe.var.dto.WfVariable;
import ru.runa.wfe.var.file.FileVariable;
import ru.runa.wfe.var.file.FileVariableImpl;
import ru.runa.wfe.var.format.ListFormat;

public class RedmineHandler extends CommonParamBasedHandler {
    
    private static final Format FORMAT_YEAR = new SimpleDateFormat("yyyy");
    private static final Format FORMAT_MONTH = new SimpleDateFormat("yyyy-MM");
    private static final Format FORMAT_DATE = new SimpleDateFormat("yyyy-MM-dd");
    private static final Format FORMAT_DATETIME = new SimpleDateFormat("yyyy-MM-dd HH:mm");
    private static final Format FORMAT_TIMESTAMP = new SimpleDateFormat("yyyyMMddHHmmss");

    private static final String CURRENT_USER = "currentUser";
    private static final String REDMINE_API_ACCESS_KEY = "redmineApiAccessKey";
    private static final String REDMINE_URL = "redmineUrl";
    private static final String DEBUG = "debug";
    
    private static final String REGEXP_NOW = "\\{now\\}";
    private static final String FILE_SUFFIX_XLS = ".xls";
    private static final String FILE_SUFFIX_XLSX = ".xlsx";

    private static final String INPUT_PARAM_CONFIG = "config";
    private static final String INPUT_PARAM_ACTIVITY = "activity";
    private static final String INPUT_PARAM_PARAMS = "params";
    private static final String INPUT_PARAM_EXCEL_FILE = "excelFile";
    private static final String INPUT_PARAM_NEW_ATTACHMENTS = "newAttachments";
    private static final String OUTPUT_PARAM_RESULT_LIST = "result";
    private static final String OUTPUT_PARAM_RESULT_ELEMENT = "result-element";

    private static final String DOT = ".";
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String FULL_NAME = "fullName";
    private static final String LABEL = "label";
    private static final String DEFAULT_STATUS = "defaultStatus";
    private static final String CLOSED = "closed";
    private static final String DEFAULT = "default";
    private static final String LIMIT = "limit";
    private static final String OFFSET = "offset";

    private static final String RELATION_TYPE_RELATES = "relates";

    private static final String USER_LOGINS = "userLogins";
    private static final String USERS = "users";
    private static final String TIME_ENTRY_ACTIVITY_NAMES = "timeEntryActivityNames";
    private static final String TIME_ENTRY_ACTIVITIES = "timeEntryActivities";
    private static final String PROJECT_NAMES = "projectNames";
    private static final String PROJECTS = "projects";
    private static final String TRACKER_NAMES = "trackerNames";
    private static final String TRACKERS = "trackers";
    private static final String STATUS_NAMES = "statusNames";
    private static final String STATUSES = "statuses";
    private static final String ISSUE_PRIORITY_NAMES = "issuePriorityNames";
    private static final String ISSUE_PRIORITIES = "issuePriorities";
    private static final String TIME_ENTRIES_FOR_ISSUE = "timeEntriesForIssue";
    private static final String ISSUE_HISTORY = "issueHistory";
    private static final String RELATED_ISSUES = "relatedIssues";
    private static final String PARENT_ISSUE = "parentIssue";
    private static final String ISSUE_BY_ID = "issueById";

    private static final String MERGE_REQUEST = "mergeRequest";
    private static final String CUSTOM_FIELD_MERGE_REQUEST = "Merge request";
    private static final String COMPLEXITY = "complexity";
    private static final String CUSTOM_FIELD_COMPLEXITY = "Сложность";

    private RedmineManager redmineManager;
    private String currentUserLogin;
    private Boolean debug;

    private UserTypeMap config;
    private Activities activity;
    private UserTypeMap parameters;
    private String excelFile;

    private ParamDef resultDef;
    private WfVariable resultVariable;
    private VariableDefinition resultVariableDefinition;
    private Stack<UserType> resultUserTypes = new Stack<>();

    @Override
    protected void executeAction(HandlerData handlerData) throws Exception {
        config = handlerData.getInputParamValue(INPUT_PARAM_CONFIG);
        if (config != null) {
            redmineManager = RedmineManagerFactory.createWithApiKey((String) config.get(REDMINE_URL), (String) config.get(REDMINE_API_ACCESS_KEY));
            currentUserLogin = (String) config.get(CURRENT_USER, "Administrator");
            debug = (Boolean) config.get(DEBUG, Boolean.FALSE);
        }
        activity = Activities.valueOf((String) handlerData.getInputParamValueNotNull(INPUT_PARAM_ACTIVITY));
        parameters = handlerData.getInputParamValue(INPUT_PARAM_PARAMS);
        excelFile = handlerData.getInputParamValue(INPUT_PARAM_EXCEL_FILE);

        Map<String, ParamDef> outParamDefs = handlerData.getOutputParams();
        if (outParamDefs.size() > 0) {
            resultDef = outParamDefs.get(OUTPUT_PARAM_RESULT_LIST);
            if (resultDef != null) {
                resultVariable = handlerData.getVariableProvider().getVariable(resultDef.getVariableName());
                resultVariableDefinition = resultVariable.getDefinition();
                resultUserTypes.push(((ListFormat) resultVariableDefinition.getFormatNotNull()).getComponentUserType(0));
            } else {
                resultDef = outParamDefs.get(OUTPUT_PARAM_RESULT_ELEMENT);
                resultVariable = handlerData.getVariableProvider().getVariable(resultDef.getVariableName());
                resultVariableDefinition = resultVariable.getDefinition();
                resultUserTypes.push(resultVariableDefinition.getUserType());
            }
        }

        List<?> result = null;
        switch (activity) {
        case getActivities:
            result = getActivities();
            break;
        case getActivityLabels:
            result = getActivityLabels();
            break;
        case getActivityIdByLabel:
            result = getActivityIdByLabel();
            break;
        case getCurrentUser:
            result = getCurrentUser();
            break;
        case getUserById:
            result = getUserById();
            break;
        case getUsers:
            result = getUsers();
            break;
        case getUserLogins:
            result = getUserLogins();
            break;
        case getProjects:
            result = getProjects();
            break;
        case getProjectNames:
            result = getProjectNames();
            break;
        case getIssuePriorities:
            result = getIssuePriorities();
            break;
        case getIssuePriorityNames:
            result = getIssuePriorityNames();
            break;
        case getStatuses:
            result = getStatuses();
            break;
        case getStatusNames:
            result = getStatusNames();
            break;
        case getTrackers:
            result = getTrackers();
            break;
        case getTrackerNames:
            result = getTrackerNames();
            break;
        case createIssue:
            result = createIssue();
            break;
        case getIssueById:
            result = getIssueById();
            break;
        case updateIssue:
            updateIssue();
            break;
        case deleteIssue:
            deleteIssue();
            break;
        case uploadAttachments:
            uploadAttachments();
            break;
        case getTimeEntryActivities:
            result = getTimeEntryActivities();
            break;
        case getTimeEntryActivityNames:
            result = getTimeEntryActivityNames();
            break;
        case createTimeEntry:
            result = createTimeEntry();
            break;
        case getTimeEntry:
            result = getTimeEntry();
            break;
        case getTimeEntriesForIssue:
            result = getTimeEntriesForIssue();
            break;
        case getTimeEntries:
            result = getTimeEntries();
            break;
        case updateTimeEntry:
            updateTimeEntry();
            break;
        case deleteTimeEntry:
            deleteTimeEntry();
            break;
        case createSpentTimeReport:
            result = createSpentTimeReport();
            break;
        case getIssueHistory:
            result = getIssueHistory();
            break;
        case getIssueLabels:
            result = getIssueLabels();
            break;
        case getActivitiesData:
            result = getActivitiesData();
            break;
        case getIssueData:
            result = getIssueData();
            break;
        case getIssuesData:
            result = getIssuesData();
            break;
        case getProjectsData:
            result = getProjectsData();
            break;
        case getTimeEntriesData:
            result = getTimeEntriesData();
            break;
        case getUsersData:
            result = getUsersData();
            break;
        default:
            throw new NotImplementedException("Activity " + activity.name() + " not implemented.");
        }
        if (result != null) {
            if (outParamDefs.get(OUTPUT_PARAM_RESULT_LIST) != null) {
                handlerData.setOutputParam(OUTPUT_PARAM_RESULT_LIST, result);
            }
            if (outParamDefs.get(OUTPUT_PARAM_RESULT_ELEMENT) != null) {
                handlerData.setOutputParam(OUTPUT_PARAM_RESULT_ELEMENT, result.size() > 0 ? result.get(0) : null);
            }
        }
    }

    private List<UserTypeMap> getActivitiesData() throws Exception {
        UserType resultUserType = resultUserTypes.peek();
        UserTypeMap result = new UserTypeMap(resultUserType);
        if (resultUserType.getAttribute("activities") != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute("activities").getFormatNotNull()).getComponentUserType(0));
            result.put("activities", getActivities());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute("activityLabels") != null) {
            result.put("activityLabels", getActivityLabels());
        }
        if (resultUserType.getAttribute("activityIdByLabel") != null) {
            result.put("activityIdByLabel", getActivityIdByLabel());
        }
        return Lists.newArrayList(result);
    }

    @SuppressWarnings("unchecked")
    private List<UserTypeMap> getIssueData() throws Exception {
        UserType resultUserType = resultUserTypes.peek();
        UserTypeMap result = new UserTypeMap(resultUserType);
        UserTypeMap issueMap = null;
        if (resultUserType.getAttribute(ISSUE_BY_ID) != null) {
            resultUserTypes.push(resultUserType.getAttribute(ISSUE_BY_ID).getUserType());
            List<UserTypeMap> issueList = getIssueById();
            issueMap = issueList.get(0);
            result.put(ISSUE_BY_ID, issueMap);
            resultUserTypes.pop();
        } else {
            throw new IllegalStateException("issue id not defined");
        }
        if (resultUserType.getAttribute(ISSUE_HISTORY) != null) {
            result.put(ISSUE_HISTORY, getIssueHistory());
        }
        if (resultUserType.getAttribute(TIME_ENTRIES_FOR_ISSUE) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(TIME_ENTRIES_FOR_ISSUE).getFormatNotNull()).getComponentUserType(0));
            result.put(TIME_ENTRIES_FOR_ISSUE, getTimeEntriesForIssue());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(PARENT_ISSUE) != null) {
            resultUserTypes.push(resultUserType.getAttribute(PARENT_ISSUE).getUserType());
            Object parentId = issueMap.get(Issue.PARENT_ID.getName());
            result.put(PARENT_ISSUE, parentId == null ? null : getParentIssue(asInteger(parentId)));
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(RELATED_ISSUES) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(RELATED_ISSUES).getFormatNotNull()).getComponentUserType(0));
            result.put(RELATED_ISSUES, getRelatedIssues((List<Integer>) issueMap.get(Issue.RELATIONS.getName())));
            resultUserTypes.pop();
        }
        return Lists.newArrayList(result);
    }

    private List<UserTypeMap> getIssuesData() throws Exception {
        UserType resultUserType = resultUserTypes.peek();
        UserTypeMap result = new UserTypeMap(resultUserType);
        if (resultUserType.getAttribute(ISSUE_PRIORITIES) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(ISSUE_PRIORITIES).getFormatNotNull()).getComponentUserType(0));
            result.put(ISSUE_PRIORITIES, getIssuePriorities());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(ISSUE_PRIORITY_NAMES) != null) {
            result.put(ISSUE_PRIORITY_NAMES, getIssuePriorityNames());
        }
        if (resultUserType.getAttribute(STATUSES) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(STATUSES).getFormatNotNull()).getComponentUserType(0));
            result.put(STATUSES, getStatuses());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(STATUS_NAMES) != null) {
            result.put(STATUS_NAMES, getStatusNames());
        }
        if (resultUserType.getAttribute(TRACKERS) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(TRACKERS).getFormatNotNull()).getComponentUserType(0));
            result.put(TRACKERS, getTrackers());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(TRACKER_NAMES) != null) {
            result.put(TRACKER_NAMES, getTrackerNames());
        }
        return Lists.newArrayList(result);
    }

    private List<UserTypeMap> getProjectsData() throws Exception {
        UserType resultUserType = resultUserTypes.peek();
        UserTypeMap result = new UserTypeMap(resultUserType);
        if (resultUserType.getAttribute(PROJECTS) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(PROJECTS).getFormatNotNull()).getComponentUserType(0));
            result.put(PROJECTS, getProjects());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(PROJECT_NAMES) != null) {
            result.put(PROJECT_NAMES, getProjectNames());
        }
        return Lists.newArrayList(result);
    }

    private List<UserTypeMap> getTimeEntriesData() throws Exception {
        UserType resultUserType = resultUserTypes.peek();
        UserTypeMap result = new UserTypeMap(resultUserType);
        if (resultUserType.getAttribute(TIME_ENTRY_ACTIVITIES) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(TIME_ENTRY_ACTIVITIES).getFormatNotNull()).getComponentUserType(0));
            result.put(TIME_ENTRY_ACTIVITIES, getTimeEntryActivities());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(TIME_ENTRY_ACTIVITY_NAMES) != null) {
            result.put(TIME_ENTRY_ACTIVITY_NAMES, getTimeEntryActivityNames());
        }
        return Lists.newArrayList(result);
    }

    private List<UserTypeMap> getUsersData() throws Exception {
        UserType resultUserType = resultUserTypes.peek();
        UserTypeMap result = new UserTypeMap(resultUserType);
        if (resultUserType.getAttribute(USERS) != null) {
            resultUserTypes.push(((ListFormat) resultUserType.getAttribute(USERS).getFormatNotNull()).getComponentUserType(0));
            result.put(USERS, getUsers());
            resultUserTypes.pop();
        }
        if (resultUserType.getAttribute(USER_LOGINS) != null) {
            result.put(USER_LOGINS, getUserLogins());
        }
        return Lists.newArrayList(result);
    }

    private List<String> getIssueLabels() throws Exception {
        /*!
        Params params = new Params()
                .add("f[]", "project_id").add("op[project_id]", "=").add("v[project_id][]", "Управление ПТ")
                .add("f[]", "status_id").add("op[status_id]", "=").add("v[status_id][]", "New")
                .add("f[]", "assigned_to_id").add("op[assigned_to_id]", "=").add("v[assigned_to_id][]", "Administrator");
                */

        List<String> issueLabels = Lists.newArrayList();
        String statusId = (String) parameters.get(Issue.STATUS_NAME.getName());
        if (Strings.isNullOrEmpty(statusId)) {
            statusId = "*";
        } else {
            statusId = getStatusByName(statusId).getId().toString();
        }
        String assignedToId = (String) parameters.get(Issue.ASSIGNEE_NAME.getName());
        if (Strings.isNullOrEmpty(assignedToId)) {
            assignedToId = "*";
        } else {
            assignedToId = getUserByLoginOrFullName(assignedToId).getId().toString();
        }
        Params params = new Params().add(LIMIT, "1000"/* TODO */).add("status_id", statusId).add("assigned_to_id", assignedToId);
        String projectId = (String) parameters.get(Issue.PROJECT_NAME.getName());
        if (!Strings.isNullOrEmpty(projectId)) {
            params.add("project_id", getProjectByName(projectId).getId().toString());
        }
        ResultsWrapper<Issue> issues = redmineManager.getIssueManager().getIssues(params);
        for (Issue issue : issues.getResults()) {
            issueLabels.add(issue.getId() + ": " + issue.getSubject());
        }
        return issueLabels;
    }

    private Map<String, String> statuses;
    private Map<String, String> users;
    private Map<String, String> priorities;
    private Map<String, String> trackers;

    private String asString(JournalDetail detail) throws RedmineException {
        String name = detail.getName();
        String oldValue = detail.getOldValue();
        String newValue = detail.getNewValue();
        switch (name) {
        case "status_id":
            name = "Статус";
            if (statuses == null) {
                statuses = new HashMap<>();
                for (IssueStatus status : redmineManager.getIssueManager().getStatuses()) {
                    statuses.put(status.getId().toString(), status.getName());
                }
            }
            oldValue = statuses.get(oldValue);
            newValue = statuses.get(newValue);
            break;
        case "assigned_to_id":
            name = "Назначено";
            if (users == null) {
                users = new HashMap<>();
                for (User user : redmineManager.getUserManager().getUsers()) {
                    users.put(user.getId().toString(), user.getFullName());
                }
            }
            oldValue = users.get(oldValue);
            newValue = users.get(newValue);
            break;
        case "priority_id":
            name = "Приоритет";
            if (priorities == null) {
                priorities = new HashMap<>();
                for (IssuePriority priority : redmineManager.getIssueManager().getIssuePriorities()) {
                    priorities.put(priority.getId().toString(), priority.getName());
                }
            }
            oldValue = priorities.get(oldValue);
            newValue = priorities.get(newValue);
            break;
        case "tracker_id":
            name = "Трекер";
            if (trackers == null) {
                trackers = new HashMap<>();
                for (Tracker tracker : redmineManager.getIssueManager().getTrackers()) {
                    trackers.put(tracker.getId().toString(), tracker.getName());
                }
            }
            oldValue = trackers.get(oldValue);
            newValue = trackers.get(newValue);
            break;
        case "estimated_hours":
            name = "Плановая трудоёмкость";
            break;
        case "subject":
            name = "Тема";
            break;
        case "description":
            name = "Описание";
            break;
        case "done_ratio":
            name = "Процент выполнения";
            break;
        case "parent_id":
            name = "Родительская задача";
            break;
        case "relates":
            name = "Связанная задача";
            break;
        case "due_date":
            name = "Срок реализации";
            break;
        case "start_date":
            name = "Дата начала";
            break;
        }
        String info = "Атрибут [" + name + "]";
        if (oldValue == null) {
            info += " добавлен [" + newValue + "]";
        } else {
            info += " изменён: было [" + oldValue + "] стало [" + newValue + "]";
        }
        return info;
    }

    private List<String> getIssueHistory() throws Exception {
        Issue issue = redmineManager.getIssueManager().getIssueById(asInteger(parameters.get(Issue.DATABASE_ID.getName())), Include.journals);
        List<String> history = Lists.newArrayList();
        List<Journal> journals = Lists.newLinkedList(issue.getJournals());
        journals.sort(new Comparator<Journal>() {
            @Override
            public int compare(Journal o1, Journal o2) {
                return o1.getCreatedOn().compareTo(o2.getCreatedOn());
            }
        });
        for (Journal journal : journals) {
            String info = "<div><span>" + FORMAT_DATETIME.format(journal.getCreatedOn()) + "</span> - <span>" + journal.getUser().getFullName()
                    + "</span></div>";
            if (!Strings.isNullOrEmpty(journal.getNotes())) {
                info += journal.getNotes();
            }
            for (JournalDetail detail : journal.getDetails()) {
                if (detail.getProperty().equals("attachment")) {
                    info = addLine(info, "Добавлен файл " + detail.getNewValue());
                } else { // attribute
                    info = addLine(info, asString(detail));
                }
            }
            history.add(info);
        }
        return history;
    }

    private String addLine(String target, String delta) {
        return target + (target.endsWith("</div>") ? "" : "<br>") + delta;
    }

    private List<FileVariable> createSpentTimeReport() throws Exception {
        return new SpentTimeReporter().go();
    }

    private void deleteTimeEntry() throws Exception {
        // TODO
    }

    private void updateTimeEntry() throws Exception {
        // TODO
    }

    private List<UserTypeMap> getTimeEntries() throws Exception {
        Map<String, String> params = Maps.newHashMap();
        params.put(OFFSET, "0");
        Object value = parameters.get(TimeEntry.COMMENT.getName());
        params.put(LIMIT, value == null || value.toString().length() == 0 ? "25" : value.toString());
        value = parameters.get(TimeEntry.ISSUE_ID.getName());
        if (value != null && !Strings.isNullOrEmpty(value.toString())) {
            params.put("issue_id", value.toString());
        }
        value = parameters.get(TimeEntry.PROJECT_NAME.getName());
        if (value != null && !Strings.isNullOrEmpty(value.toString())) {
            params.put("project_id", getProjectByName(value.toString()).getId().toString());
        }
        value = parameters.get(TimeEntry.ACTIVITY_NAME.getName());
        if (value != null && !Strings.isNullOrEmpty(value.toString())) {
            params.put("activity_id", getTimeEntryActivityByName(value.toString()).getId().toString());
        }
        value = parameters.get(TimeEntry.USER_NAME.getName());
        if (value != null && !Strings.isNullOrEmpty(value.toString())) {
            params.put("user_id", getUserByLoginOrFullName(value.toString()).getId().toString());
        }
        value = parameters.get(TimeEntry.SPENT_ON.getName());
        if (value != null) {
            params.put("spent_on", FORMAT_DATE.format(value));
        } else {
            value = parameters.get(TimeEntry.CREATED_ON.getName());
            Object value2 = parameters.get(TimeEntry.UPDATED_ON.getName());
            if (value != null || value2 != null) {
                params.put("spent_on", "><" + FORMAT_DATE.format(value != null ? value : new Date(0)) + "|"
                        + FORMAT_DATE.format(value2 != null ? value2 : new Date()));
            }
        }
        List<UserTypeMap> result = Lists.newArrayList();
        for (TimeEntry timeEntry : redmineManager.getTimeEntryManager().getTimeEntries(params).getResults()) {
            result.add(asUserTypeMap(timeEntry));
        }
        save(result);
        return result;
    }

    private List<UserTypeMap> getTimeEntriesForIssue() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (TimeEntry entry : redmineManager.getTimeEntryManager().getTimeEntriesForIssue(asInteger(parameters.get(Issue.DATABASE_ID.getName())))) {
            result.add(asUserTypeMap(entry));
        }
        save(result);
        return result;
    }

    private List<UserTypeMap> getTimeEntry() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        // TODO
        save(result);
        return result;
    }

    private List<UserTypeMap> createTimeEntry() throws Exception {
        TimeEntry entry = asTimeEntry(parameters, null);
        if (entry.getHours() != null && entry.getHours() > 0) {
            redmineManager.setOnBehalfOfUser(entry.getUserName());
            entry = redmineManager.getTimeEntryManager().createTimeEntry(entry);
            redmineManager.setOnBehalfOfUser(null);
            if (resultDef != null) {
                entry.setHours(0f);
                List<UserTypeMap> result = Lists.newArrayList(asUserTypeMap(entry));
                save(result);
                return result;
            }

        }
        return null;
    }

    private TimeEntry asTimeEntry(UserTypeMap utm, TimeEntry entry) throws RedmineException {
        if (entry == null) {
            entry = TimeEntryFactory.create();
        }
        entry.setHours(asFloat(utm.get(TimeEntry.HOURS.getName())));
        entry.setComment((String) utm.get(TimeEntry.COMMENT.getName()));
        entry.setIssueId(asInteger(utm.get(TimeEntry.ISSUE_ID.getName())));
        String projectName = (String) utm.get(TimeEntry.PROJECT_NAME.getName());
        entry.setProjectId(getProjectByName(projectName).getId());
        String activityName = (String) utm.get(TimeEntry.ACTIVITY_NAME.getName());
        entry.setActivityId(getTimeEntryActivityByName(activityName).getId());
        User user = getUserByLoginOrFullName((String) utm.get(TimeEntry.USER_NAME.getName()));
        entry.setUserId(user.getId());
        entry.setUserName(user.getLogin());
        entry.setCreatedOn((Date) utm.get(TimeEntry.CREATED_ON.getName()));
        entry.setSpentOn((Date) utm.get(TimeEntry.SPENT_ON.getName()));
        entry.setUpdatedOn((Date) utm.get(TimeEntry.UPDATED_ON.getName()));
        return entry;
    }

    private TimeEntryActivity getTimeEntryActivityByName(String name) throws RedmineException {
        for (TimeEntryActivity activity : redmineManager.getTimeEntryManager().getTimeEntryActivities()) {
            if (activity.getName().equals(name)) {
                return activity;
            }
        }
        throw new RedmineException("TimeEntryActivity '" + name + "' not found");
    }

    private UserTypeMap asUserTypeMap(TimeEntry entry) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(TimeEntry.DATABASE_ID.getName(), entry.getId());
        utm.put(TimeEntry.HOURS.getName(), entry.getHours());
        utm.put(TimeEntry.COMMENT.getName(), entry.getComment());
        utm.put(TimeEntry.ISSUE_ID.getName(), entry.getIssueId());
        utm.put(TimeEntry.PROJECT_ID.getName(), entry.getProjectId());
        utm.put(TimeEntry.PROJECT_NAME.getName(), entry.getProjectName());
        utm.put(TimeEntry.ACTIVITY_ID.getName(), entry.getActivityId());
        utm.put(TimeEntry.ACTIVITY_NAME.getName(), entry.getActivityName());
        utm.put(TimeEntry.USER_ID.getName(), entry.getUserId());
        utm.put(TimeEntry.USER_NAME.getName(), entry.getUserName());
        utm.put(TimeEntry.CREATED_ON.getName(), entry.getCreatedOn());
        utm.put(TimeEntry.SPENT_ON.getName(), entry.getSpentOn());
        utm.put(TimeEntry.UPDATED_ON.getName(), entry.getUpdatedOn());
        return utm;
    }

    private List<String> getTimeEntryActivityNames() throws Exception {
        List<String> result = Lists.newArrayList();
        for (TimeEntryActivity activity : redmineManager.getTimeEntryManager().getTimeEntryActivities()) {
            result.add(activity.getName());
        }
        return result;
    }

    private List<UserTypeMap> getTimeEntryActivities() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (TimeEntryActivity activity : redmineManager.getTimeEntryManager().getTimeEntryActivities()) {
            result.add(asUserTypeMap(activity));
        }
        save(result);
        return result;
    }

    private UserTypeMap asUserTypeMap(TimeEntryActivity activity) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(ID, activity.getId());
        utm.put(NAME, activity.getName());
        utm.put(DEFAULT, activity.isDefault());
        return utm;
    }

    private void uploadAttachments() throws Exception {
        @SuppressWarnings("unchecked")
        List<FileVariable> fileList = (List<FileVariable>) parameters.get(INPUT_PARAM_NEW_ATTACHMENTS);
        Set<FileVariable> validFiles = new HashSet<>();
        for (FileVariable file : fileList) {
            if (file != null) {
                if (file.getName() != null) {
                    validFiles.add(file);
                }
            }
        }
        Integer issueId = asInteger(parameters.get(Issue.DATABASE_ID.getName()));
        redmineManager.setOnBehalfOfUser(currentUserLogin);
        Issue issue = redmineManager.getIssueManager().getIssueById(issueId, Include.attachments);
        Collection<Attachment> collect = upload(validFiles, redmineManager.getAttachmentManager());
        if ((collect != null) && (collect.size() > 0)) {
            issue.addAttachments(collect);
            redmineManager.getIssueManager().update(issue);
        }
        redmineManager.setOnBehalfOfUser(null);
        fileList.clear();
    }

    private void removeUploadedAttachments(Collection<Attachment> attachments, AttachmentManager attachmentManager) throws RedmineException {
        RedmineException exception = null;
        for (Attachment attachment : attachments) {
            try {
                if (attachment != null) {
                    attachmentManager.delete(attachment.getId());
                }
            } catch (RedmineException e) {
                exception = e;
            }
        }
        if (exception != null) {
            throw exception;
        }
    }

    private Collection<Attachment> upload(Set<FileVariable> files, AttachmentManager attachmentManager) throws RedmineException {
        Collection<Attachment> result = null;
        Collection<Attachment> interimResult = new ArrayList<Attachment>();
        try {
            for (FileVariable file : files) {
                byte[] buffer = file.getData();
                String contentType = file.getContentType();
                interimResult.add(attachmentManager.uploadAttachment(file.getName(), contentType != null ? contentType : "application/binary",
                        new ByteArrayInputStream(buffer != null ? buffer : new byte[0]), buffer != null ? buffer.length : 0));
            }
            result = interimResult;
            interimResult = null;
        } catch (IOException e) {
            Throwables.propagate(e);
        } finally {
            if (interimResult != null) {
                removeUploadedAttachments(interimResult, attachmentManager);
                interimResult.clear();
            }
        }
        return result;
    }

    private void deleteIssue() throws Exception {
        redmineManager.getIssueManager().deleteIssue(asInteger(parameters.get(Issue.DATABASE_ID.getName())));
    }

    private void updateIssue() throws Exception {
        Issue issue = asIssue(parameters, getIssueById(asInteger(parameters.get(Issue.DATABASE_ID.getName()))));
        redmineManager.setOnBehalfOfUser(currentUserLogin);
        redmineManager.getIssueManager().update(issue);
        issue.setNotes(null);
        updateRelations(issue, parameters);
        redmineManager.setOnBehalfOfUser(null);
    }

    private List<UserTypeMap> getIssueById() throws Exception {
        return Lists.newArrayList(asUserTypeMap(getIssueById(asInteger(parameters.get(Issue.DATABASE_ID.getName())))));
    }
    
    private Issue getIssueById(int id) throws RedmineException {
        return redmineManager.getIssueManager().getIssueById(id, Include.relations, Include.attachments);
    }

    private UserTypeMap getParentIssue(int parentId) throws Exception {
        return asUserTypeMap(redmineManager.getIssueManager().getIssueById(parentId));
    }

    private List<UserTypeMap> getRelatedIssues(List<Integer> relations) throws Exception {
        if (relations != null) {
            List<UserTypeMap> result = Lists.newArrayList();
            for (int relationId : relations) {
                result.add(asUserTypeMap(redmineManager.getIssueManager().getIssueById(relationId)));
            }
            return result;
        } else {
            return null;
        }
    }

    private UserTypeMap asUserTypeMap(Issue issue) throws RedmineException {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(Issue.DATABASE_ID.getName(), issue.getId());
        utm.put(Issue.PARENT_ID.getName(), issue.getParentId());
        utm.put(Issue.PROJECT_ID.getName(), issue.getProjectId());
        utm.put(Issue.PROJECT_NAME.getName(), issue.getProjectName());
        utm.put(Issue.SUBJECT.getName(), issue.getSubject());
        utm.put(Issue.DESCRIPTION.getName(), issue.getDescription());
        utm.put(Issue.STATUS_ID.getName(), issue.getStatusId());
        utm.put(Issue.STATUS_NAME.getName(), issue.getStatusName());
        utm.put(Issue.PRIORITY_ID.getName(), issue.getPriorityId());
        utm.put(Issue.PRIORITY_TEXT.getName(), issue.getPriorityText());
        utm.put(Issue.ASSIGNEE_ID.getName(), issue.getAssigneeId());
        utm.put(Issue.ASSIGNEE_NAME.getName(), issue.getAssigneeName());
        Integer assigneeId = issue.getAssigneeId();
        if (assigneeId != null) {
            User assignee = redmineManager.getUserManager().getUserById(assigneeId);
            if (assignee != null) {
                utm.put(Issue.ASSIGNEE_NAME.getName(), assignee.getLogin());
            }
        }
        utm.put(Issue.START_DATE.getName(), issue.getStartDate());
        utm.put(Issue.DUE_DATE.getName(), issue.getDueDate());
        utm.put(Issue.DONE_RATIO.getName(), issue.getDoneRatio());
        utm.put(Issue.ESTIMATED_HOURS.getName(), issue.getEstimatedHours());
        utm.put(Issue.SPENT_HOURS.getName(), issue.getSpentHours());
        utm.put(Issue.AUTHOR_ID.getName(), issue.getAuthorId());
        utm.put(Issue.AUTHOR_NAME.getName(), issue.getAuthorName());
        utm.put(Issue.CREATED_ON.getName(), issue.getCreatedOn());
        utm.put(Issue.UPDATED_ON.getName(), issue.getUpdatedOn());
        utm.put(Issue.CLOSED_ON.getName(), issue.getClosedOn());
        Tracker tracker = issue.getTracker();
        if (tracker != null) {
            utm.put(Issue.TRACKER.getName() + DOT + ID, tracker.getId());
            utm.put(Issue.TRACKER.getName() + DOT + NAME, tracker.getName());
        }
        List<Integer> issueToIds = Lists.newArrayList();
        if (issue.getRelations().size() > 0) {
            for (IssueRelation relation : issue.getRelations()) {
                issueToIds.add(issue.getId().equals(relation.getIssueToId()) ? relation.getIssueId() : relation.getIssueToId());
            }
        }
        utm.put(Issue.RELATIONS.getName(), issueToIds);
        if (issue.getCustomFieldByName(CUSTOM_FIELD_MERGE_REQUEST) != null) {
            utm.put(MERGE_REQUEST, issue.getCustomFieldByName(CUSTOM_FIELD_MERGE_REQUEST).getValue());
        }
        if (issue.getCustomFieldByName(CUSTOM_FIELD_COMPLEXITY) != null) {
            utm.put(COMPLEXITY, issue.getCustomFieldByName(CUSTOM_FIELD_COMPLEXITY).getValue());
        }
        List<FileVariable> files = null;
        for (Attachment attachment : issue.getAttachments()) {
            byte[] content = redmineManager.getAttachmentManager().downloadAttachmentContent(attachment);
            if (files == null) {
                files = Lists.newArrayList();
            }
            files.add(new FileVariableImpl(attachment.getFileName(), content, attachment.getContentType()));
        }
        utm.put("files", files);
        return utm;
    }

    private List<UserTypeMap> createIssue() throws Exception {
        Issue issue = asIssue(parameters, null);
        redmineManager.setOnBehalfOfUser(currentUserLogin);
        Issue newIssue = redmineManager.getIssueManager().createIssue(issue);
        updateRelations(newIssue, parameters);
        redmineManager.setOnBehalfOfUser(null);
        if (resultDef != null) {
            List<UserTypeMap> result = Lists.newArrayList(asUserTypeMap(getIssueById(newIssue.getId())));
            save(result);
            return result;
        }
        return null;
    }

    private Issue asIssue(UserTypeMap utm, Issue issue) throws RedmineException {
        Project project = getProjectByName((String) utm.get(Issue.PROJECT_NAME.getName()));
        if (issue == null) {
            issue = IssueFactory.create(project.getId(), (String) utm.get(Issue.SUBJECT.getName()));
        }
        issue.setParentId(asInteger(utm.get(Issue.PARENT_ID.getName())));
        issue.setDescription((String) utm.get(Issue.DESCRIPTION.getName()));
        Object value = utm.get(Issue.STATUS_NAME.getName());
        if (value == null) {
            value = utm.get(Issue.STATUS_ID.getName());
        } else {
            value = getStatusByName(value.toString()).getId();
        }
        if (value == null) {
            throw new RedmineException("Issue status undefined");
        }
        issue.setStatusId(asInteger(value));
        issue.setStatusName((String) utm.get(Issue.STATUS_NAME.getName()));
        value = utm.get(Issue.PRIORITY_TEXT.getName());
        if (value == null) {
            value = utm.get(Issue.PRIORITY_ID.getName());
        } else {
            value = getIssuePriorityByName(value.toString()).getId();
        }
        if (value == null) {
            throw new RedmineException("Issue priority undefined");
        }
        issue.setPriorityId(asInteger(value));
        value = utm.get(Issue.ASSIGNEE_NAME.getName());
        if (value == null) {
            value = utm.get(Issue.ASSIGNEE_ID.getName());
        } else {
            value = getUserByLoginOrFullName(value.toString()).getId();
        }
        if (value == null) {
            throw new RedmineException("Assignee undefined");
        }
        issue.setAssigneeId(asInteger(value));
        issue.setAssigneeName((String) utm.get(Issue.ASSIGNEE_NAME.getName()));
        issue.setStartDate((Date) utm.get(Issue.START_DATE.getName()));
        issue.setDueDate((Date) utm.get(Issue.DUE_DATE.getName()));
        issue.setDoneRatio(asInteger(utm.get(Issue.DONE_RATIO.getName())));
        issue.setEstimatedHours(asFloat(utm.get(Issue.ESTIMATED_HOURS.getName())));
        issue.setSpentHours(asFloat(utm.get(Issue.SPENT_HOURS.getName())));
        issue.setAuthorId(asInteger(utm.get(Issue.AUTHOR_ID.getName())));
        issue.setAuthorName((String) utm.get(Issue.AUTHOR_NAME.getName()));
        issue.setCreatedOn((Date) utm.get(Issue.CREATED_ON.getName()));
        issue.setUpdatedOn((Date) utm.get(Issue.UPDATED_ON.getName()));
        issue.setClosedOn((Date) utm.get(Issue.CLOSED_ON.getName()));
        issue.setNotes((String) utm.get(Issue.NOTES.getName()));
        String trackerName = (String) utm.get(Issue.TRACKER.getName() + DOT + NAME);
        if (trackerName != null) {
            issue.setTracker(project.getTrackerByName(trackerName));
        }
        issue.clearCustomFields();
        value = utm.get(MERGE_REQUEST);
        if (value != null) {
            Integer id = null;
            List<CustomFieldDefinition> defs = redmineManager.getCustomFieldManager().getCustomFieldDefinitions();
            for (CustomFieldDefinition def : defs) {
                if (CUSTOM_FIELD_MERGE_REQUEST.equals(def.getName())) {
                    id = def.getId();
                    break;
                }
            }
            if (id != null) {
                issue.addCustomField(CustomFieldFactory.create(id, CUSTOM_FIELD_MERGE_REQUEST, (String) value));
            }
        }
        value = utm.get(COMPLEXITY);
        if (value != null) {
            Integer id = null;
            List<CustomFieldDefinition> defs = redmineManager.getCustomFieldManager().getCustomFieldDefinitions();
            for (CustomFieldDefinition def : defs) {
                if (CUSTOM_FIELD_COMPLEXITY.equals(def.getName())) {
                    id = def.getId();
                    break;
                }
            }
            if (id != null) {
                issue.addCustomField(CustomFieldFactory.create(id, CUSTOM_FIELD_COMPLEXITY, (String) value));
            }
        }
        return issue;
    }
    
    private void updateRelations(Issue issue, UserTypeMap utm) throws RedmineException {
        Objects.requireNonNull(issue);
        Objects.requireNonNull(utm);
        if (issue.getId() != null) {
            Object value = utm.get(Issue.RELATIONS.getName());
            if (value != null) {
                @SuppressWarnings("unchecked")
                List<Long> utmIssueToIds = (List<Long>) value;
                List<Long> issueToIds = Lists.newArrayList();
                for (IssueRelation relation : issue.getRelations()) {
                    Long issueToId = relation.getIssueId().longValue();
                    issueToIds.add(issueToId);
                    if (!utmIssueToIds.contains(issueToId)) {
                        redmineManager.getIssueManager().deleteRelation(relation.getId());
                    }
                }
                for (Long issueToId : utmIssueToIds) {
                    if (issueToId != null && !issueToIds.contains(issueToId)) {
                        redmineManager.getIssueManager().createRelation(issue.getId(), asInteger(issueToId), RELATION_TYPE_RELATES);
                    }
                }
            }
        }
    }

    private Float asFloat(Object value) {
        if (value != null && value instanceof Double) {
            return ((Double) value).floatValue();
        }
        return null;
    }
    
    private Integer asInteger(Object value) {
        if (value != null) {
            if (value instanceof Long) {
                return ((Long) value).intValue();
            } else if (value instanceof Integer) {
                return (Integer) value;
            }
        }
        return null;
    }
    
    private Project getProjectByName(String name) throws RedmineException {
        for (Project project : redmineManager.getProjectManager().getProjects()) {
            if (project.getName().equals(name)) {
                return project;
            }
        }
        throw new RedmineException("Project '" + name + "' not found");
    }

    private List<String> getTrackerNames() throws Exception {
        List<String> result = Lists.newArrayList();
        for (Tracker tracker : redmineManager.getIssueManager().getTrackers()) {
            result.add(tracker.getName());
        }
        return result;
    }

    private List<UserTypeMap> getTrackers() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (Tracker tracker : redmineManager.getIssueManager().getTrackers()) {
            result.add(asUserTypeMap(tracker));
        }
        save(result);
        return result;
    }

    private UserTypeMap asUserTypeMap(Tracker tracker) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(ID, tracker.getId());
        utm.put(NAME, tracker.getName());
        return utm;
    }

    private IssueStatus getStatusByName(String name) throws RedmineException {
        for (IssueStatus status : redmineManager.getIssueManager().getStatuses()) {
            if (status.getName().equals(name)) {
                return status;
            }
        }
        throw new RedmineException("Issue status '" + name + "' not found");
    }

    private List<String> getStatusNames() throws RedmineException {
        List<String> result = Lists.newArrayList();
        for (IssueStatus status : redmineManager.getIssueManager().getStatuses()) {
            result.add(status.getName());
        }
        return result;
    }

    private List<UserTypeMap> getStatuses() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (IssueStatus status : redmineManager.getIssueManager().getStatuses()) {
            result.add(asUserTypeMap(status));
        }
        save(result);
        return result;
    }

    private UserTypeMap asUserTypeMap(IssueStatus priority) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(ID, priority.getId());
        utm.put(NAME, priority.getName());
        utm.put(CLOSED, priority.isClosed());
        utm.put(DEFAULT_STATUS, priority.isDefaultStatus());
        return utm;
    }

    private List<String> getIssuePriorityNames() throws Exception {
        List<String> result = Lists.newArrayList();
        for (IssuePriority priority : redmineManager.getIssueManager().getIssuePriorities()) {
            result.add(priority.getName());
        }
        return result;
    }

    private IssuePriority getIssuePriorityByName(String name) throws RedmineException {
        for (IssuePriority priority : redmineManager.getIssueManager().getIssuePriorities()) {
            if (priority.getName().equals(name)) {
                return priority;
            }
        }
        throw new RedmineException("IssuePriority '" + name + "' not found");
    }

    private List<UserTypeMap> getIssuePriorities() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (IssuePriority priority : redmineManager.getIssueManager().getIssuePriorities()) {
            result.add(asUserTypeMap(priority));
        }
        save(result);
        return result;
    }

    private UserTypeMap asUserTypeMap(IssuePriority priority) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(ID, priority.getId());
        utm.put(NAME, priority.getName());
        utm.put(DEFAULT, priority.isDefault());
        return utm;
    }

    private List<String> getProjectNames() throws Exception {
        List<String> result = Lists.newArrayList();
        for (Project project : redmineManager.getProjectManager().getProjects()) {
            result.add(project.getName());
        }
        return result;
    }

    private List<UserTypeMap> getProjects() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (Project project : redmineManager.getProjectManager().getProjects()) {
            result.add(asUserTypeMap(project));
        }
        save(result);
        return result;
    }

    private UserTypeMap asUserTypeMap(Project project) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(Project.DATABASE_ID.getName(), project.getId());
        utm.put(Project.STRING_IDENTIFIER.getName(), project.getIdentifier());
        utm.put(Project.NAME.getName(), project.getName());
        utm.put(Project.DESCRIPTION.getName(), project.getDescription());
        return utm;
    }

    private List<String> getUserLogins() throws Exception {
        List<String> result = Lists.newArrayList();
        for (User user : redmineManager.getUserManager().getUsers()) {
            result.add(user.getLogin());
        }
        return result;
    }

    private List<UserTypeMap> getUsers() throws Exception {
        List<UserTypeMap> result = Lists.newArrayList();
        for (User user : redmineManager.getUserManager().getUsers()) {
            result.add(asUserTypeMap(user));
        }
        save(result);
        return result;
    }

    private List<UserTypeMap> getUserById() throws Exception {
        Integer id = asInteger(parameters.get(User.ID.getName()));
        if (id == null) {
            return Lists.newArrayList();
        } else {
            return Lists.newArrayList(asUserTypeMap(redmineManager.getUserManager().getUserById(id)));
        }
    }

    private User getUserByLoginOrFullName(String login) throws RedmineException {
        for (User user : redmineManager.getUserManager().getUsers()) {
            if (user.getLogin().equals(login) || user.getFullName().equals(login)) {
                return user;
            }
        }
        throw new RedmineException("User '" + login + "' not found");
    }

    private List<UserTypeMap> getCurrentUser() throws Exception {
        return Lists.newArrayList(asUserTypeMap(redmineManager.getUserManager().getCurrentUser()));
    }
    
    private UserTypeMap asUserTypeMap(User user) {
        UserTypeMap utm = new UserTypeMap(resultUserTypes.peek());
        utm.put(User.ID.getName(), user.getId());
        utm.put(User.LOGIN.getName(), user.getLogin());
        Integer status = user.getStatus();
        if (status != null) {
            utm.put(User.STATUS.getName(), status == 1 ? "ACTIVE" : status == 3 ? "LOCKED" : "UNKNOWN");
        }
        utm.put(User.LAST_LOGIN_ON.getName(), user.getLastLoginOn());
        utm.put(User.FIRST_NAME.getName(), user.getFirstName());
        utm.put(User.LAST_NAME.getName(), user.getLastName());
        utm.put(FULL_NAME, user.getFullName());
        utm.put(User.CREATED_ON.getName(), user.getCreatedOn());
        utm.put(User.API_KEY.getName(), user.getApiKey());
        utm.put(User.MAIL.getName(), user.getMail());
        return utm;
    }

    private List<String> getActivityIdByLabel() throws Exception {
        String label = (String) parameters.get(LABEL);
        List<String> result = Lists.newArrayList();
        for (Activities activity : Activities.values()) {
            if (activity.label.equals(label)) {
                result.add(activity.name());
                break;
            }
        }
        return result;
    }

    private List<String> getActivityLabels() throws Exception {
        List<String> result = Lists.newArrayList();
        for (Activities activity : Activities.values()) {
            if (activity.visible) {
                result.add(activity.label);
            }
        }
        return result;
    }

    private List<UserTypeMap> getActivities() throws Exception {
        return getActivities(null);
    }

    private List<UserTypeMap> getActivities(UserType resultUserType) throws Exception {
        resultUserType = (resultUserType == null ? resultUserTypes.peek() : resultUserType);
        List<VariableDefinition> variableDefinitions = resultUserType.getAttributes();
        List<UserTypeMap> result = Lists.newArrayList();
        for (Activities activity : Activities.values()) {
            UserTypeMap userTypeMap = new UserTypeMap(resultUserType);
            String firstField = variableDefinitions.get(0).getName();
            userTypeMap.put(firstField, activity.name());
            String secondField = variableDefinitions.get(1).getName();
            userTypeMap.put(secondField, activity.label);
            result.add(userTypeMap);
        }
        save(result);
        return result;
    }

    private enum Activities {
        getActivities("Получить список действий в Redmine", false),
        getActivityLabels("Получить список названий действий в Redmine", false),
        getActivityIdByLabel("Получить идентификатор действия в Redmine по названию", false),
        getCurrentUser("Получить текущего пользователя", true),
        getUserById("Получить пользователя по идентификатору", true),
        getUsers("Получить список пользователей", false),
        getUserLogins("Получить список логинов пользователей", false),
        getProjects("Получить список проектов", false),
        getProjectNames("Получить список названий проектов", false),
        getIssuePriorities("Получить список приоритетов задач", false),
        getIssuePriorityNames("Получить список названий приоритетов задач", false),
        getStatuses("Получить список статусов задач", false),
        getStatusNames("Получить список названий статусов задач", false),
        getTrackers("Получить список трекеров задач", false),
        getTrackerNames("Получить список названий трекеров задач", false),
        createIssue("Создать задачу", true),
        getIssueById("Получить задачу по идентификатору", true),
        updateIssue("Внести изменения в задачу", true),
        deleteIssue("Удалить задачу", true),
        uploadAttachments("Добавить приложения к задаче", true),
        getTimeEntryActivities("Получить список действий для затрат времени", false),
        getTimeEntryActivityNames("Получить список названий действий для затрат времени", false),
        createTimeEntry("Ввести затраченное время", true),
        getTimeEntry("Получить затраченное время", true),
        getTimeEntriesForIssue("Получить затраты времени для задачи", false),
        getTimeEntries("Получить затраты времени по заданному критерию поиска", true),
        updateTimeEntry("Изменить затраченное время", true),
        deleteTimeEntry("Удалить затраченное время", true),
        createSpentTimeReport("Создать отчёт о затраченном времени", true),
        getIssueHistory("Получить историю задачи", false),
        getIssueLabels("Получить список задач", true),
        getIssueData("Получить информацию о задаче", true),
        getIssuesData("Получить базовую информацию для задач", true),
        getUsersData("Получить информацию о пользователях", true),
        getProjectsData("Получить информацию о проектах", true),
        getActivitiesData("Получить информацию о действиях пользователя в Redmine", true),
        getTimeEntriesData("Получить информацию о действиях для затрат времени", true);

        private String label;
        private boolean visible;

        private Activities(String label, boolean visible) {
            this.label = label;
            this.visible = visible;
        }

    }
    
    private void save(List<UserTypeMap> data) throws IOException {
        if (!debug || Strings.isNullOrEmpty(excelFile)) {
            return;
        }
        Workbook wb = null;
        if (excelFile.endsWith(FILE_SUFFIX_XLS)) {
            wb = new HSSFWorkbook();
        } else if (excelFile.endsWith(FILE_SUFFIX_XLSX)) {
            wb = new XSSFWorkbook();
        } else {
            return;
        }
        Sheet sheet = wb.createSheet();
        int rowNum = 0;
        UserType userType = null;
        for (UserTypeMap dataEntry : data) {
            int columnNum = 0;
            Row row = sheet.createRow(rowNum++);
            if (rowNum == 1) {
                userType = dataEntry.getUserType();
                for (VariableDefinition vd : userType.getAttributes()) {
                    row.createCell(columnNum++).setCellValue(vd.getName());
                }
                columnNum = 0;
                row = sheet.createRow(rowNum++);
            }
            for (VariableDefinition vd : userType.getAttributes()) {
                Cell cell = row.createCell(columnNum++);
                Object value = dataEntry.getAttributeValue(vd.getName()).getValue();
                if (value != null) {
                    cell.setCellValue(value.toString());
                }
            }
        }
        try (OutputStream os = new FileOutputStream(excelFile.replaceAll(REGEXP_NOW, FORMAT_TIMESTAMP.format(new Date())))) {
            wb.write(os);
        } finally {
            wb.close();
        }
    }

    private class SpentTimeReporter {

        private static final String DELIMITER = "\u25C6"; // Black diamond
        private static final String SUMMATION = "\u2211";
        private static final String TOTAL = SUMMATION + " Итог";
        private static final String SPENT_TIME_REPORT_FILENAME = "RedmineSpentTimeReport_{now}.xlsx";

        private static final String RM_PROJECT_ID = "project_id";
        private static final String RM_USER_ID = "user_id";
        private static final String RM_ACTIVITY_ID = "activity_id";
        private static final String RM_ISSUE_ID = "issue_id";
        private static final String RM_SPENT_ON = "spent_on";

        private static final String PROJECT = "Проект";
        private static final String USER = "Пользователь";
        private static final String ACTIVITY = "Деятельность";
        private static final String ISSUE = "Задача";

        private static final String YEAR = "Год";
        private static final String MONTH = "Месяц";

        private static final String PARAM_DETAIL = "detail";
        private static final String PARAM_USER_LOGIN = "userLogin";
        private static final String PARAM_USER_GROUPING = "userGrouping";
        private static final String PARAM_ACTIVITY_NAME = "activityName";
        private static final String PARAM_ACTIVITY_GROUPING = "activityGrouping";
        private static final String PARAM_PROJECT_NAME = "projectName";
        private static final String PARAM_PROJECT_GROUPING = "projectGrouping";
        private static final String PARAM_ISSUE_ID = "issueId";
        private static final String PARAM_ISSUE_GROUPING = "issueGrouping";
        private static final String PARAM_END_DATE = "endDate";
        private static final String PARAM_START_DATE = "startDate";

        private static final int GROUPING_COLUMN_WIDTH = 25 * 256; // ~25 chars
        private static final int TIME_COLUMN_WIDTH = 10 * 256; // ~10 chars

        private Map<Integer, Issue> issueCache = new HashMap<>();
        private Map<String, String> groupings = new TreeMap<>();
        private Map<String, Map<String, Float>> data = new TreeMap<>();
        private Format detailFormat = FORMAT_DATE;

        private List<FileVariable> go() throws Exception {
            Map<String, String> params = Maps.newHashMap();
            params.put(LIMIT, "100");
            Object value = parameters.get(PARAM_ISSUE_ID);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                params.put(RM_ISSUE_ID, value.toString());
            }
            value = parameters.get(PARAM_PROJECT_NAME);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                params.put(RM_PROJECT_ID, getProjectByName(value.toString()).getId().toString());
            }
            value = parameters.get(PARAM_ACTIVITY_NAME);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                params.put(RM_ACTIVITY_ID, getTimeEntryActivityByName(value.toString()).getId().toString());
            }
            value = parameters.get(PARAM_USER_LOGIN);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                params.put(RM_USER_ID, getUserByLoginOrFullName(value.toString()).getId().toString());
            }
            value = parameters.get(PARAM_START_DATE);
            Object value2 = parameters.get(PARAM_END_DATE);
            params.put(RM_SPENT_ON,
                    "><" + FORMAT_DATE.format(value != null ? value : new Date(0)) + "|" + FORMAT_DATE.format(value2 != null ? value2 : new Date()));
            // Detail
            String detail = parameters.get(PARAM_DETAIL).toString();
            if (detail.equals(MONTH)) {
                detailFormat = FORMAT_MONTH;
            } else if (detail.equals(YEAR)) {
                detailFormat = FORMAT_YEAR;
            }
            // Grouping
            value = parameters.get(PARAM_PROJECT_GROUPING);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                groupings.put(value.toString(), PROJECT);
            }
            value = parameters.get(PARAM_USER_GROUPING);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                groupings.put(value.toString(), USER);
            }
            value = parameters.get(PARAM_ACTIVITY_GROUPING);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                groupings.put(value.toString(), ACTIVITY);
            }
            value = parameters.get(PARAM_ISSUE_GROUPING);
            if (value != null && !Strings.isNullOrEmpty(value.toString())) {
                groupings.put(value.toString(), ISSUE);
            }

            Integer offset = 0;
            do {
                List<TimeEntry> entries = redmineManager.getTimeEntryManager().getTimeEntries(params).getResults();
                if (entries.size() > 0) {
                    for (TimeEntry entry : entries) {
                        if (entry.getHours().floatValue() != 0) {
                            processTimeEntry(entry);
                        }
                    }
                    params.put(OFFSET, (offset += entries.size()).toString());
                } else {
                    break;
                }
            } while (true);
            return save();
        }

        private void processTimeEntry(TimeEntry entry) throws RedmineException {
            for (int level = 0; level <= groupings.size(); level++) {
                String entryKey = key(entry, level);
                Map<String, Float> line = data.get(entryKey);
                if (line == null) {
                    line = new TreeMap<>();
                    data.put(entryKey, line);
                }
                // Detail
                String detailKey = detailFormat.format(entry.getSpentOn());
                Float time = line.get(detailKey);
                if (time == null) {
                    time = new Float(0);
                }
                time += entry.getHours();
                line.put(detailKey, time);
                // Total
                time = line.get(TOTAL);
                if (time == null) {
                    time = new Float(0);
                }
                time += entry.getHours();
                line.put(TOTAL, time);
            }
        }

        private String key(TimeEntry entry, int level) throws RedmineException {
            StringBuffer key = new StringBuffer("");
            String[] groupValues = groupings.values().toArray(new String[] {});
            for (Integer i = 0; i < level; i++) {
                String groupValue;
                switch (groupValues[i]) {
                case PROJECT:
                    groupValue = entry.getProjectName();
                    break;
                case USER:
                    groupValue = entry.getUserName();
                    break;
                case ACTIVITY:
                    groupValue = entry.getActivityName();
                    break;
                default:
                    Issue issue = getIssue(entry.getIssueId());
                    groupValue = issue.getTracker().getName() + " #" + issue.getId() + ": " + issue.getSubject();
                    break;
                }
                key.append((key.length() > 0 ? DELIMITER : "") + groupValue);
            }
            if (key.length() == 0) {
                key.append(TOTAL);
            }
            return key.toString();
        }

        private Issue getIssue(int issueId) throws RedmineException {
            Issue issue = issueCache.get(issueId);
            if (issue == null) {
                issue = getIssueById(issueId);
                issueCache.put(issueId, issue);
            }
            return issue;
        }

        private List<FileVariable> save() throws IOException {
            if (!debug && resultDef == null) {
                return null;
            }
            String filePath = excelFile == null ? SPENT_TIME_REPORT_FILENAME : excelFile;
            Workbook wb = null;
            if (filePath.endsWith(FILE_SUFFIX_XLS)) {
                wb = new HSSFWorkbook();
            } else if (filePath.endsWith(FILE_SUFFIX_XLSX)) {
                wb = new XSSFWorkbook();
            } else {
                return null;
            }
            CellStyle numberCellStyle = wb.createCellStyle();
            numberCellStyle.setAlignment(HorizontalAlignment.RIGHT);
            Sheet sheet = wb.createSheet();
            if (data.size() > 0) {
                int rowNum = 0;
                Set<String> columnNames = data.get(TOTAL).keySet();
                for (Map.Entry<String, Map<String, Float>> line : data.entrySet()) {
                    int columnNum = 0;
                    Row row = sheet.createRow(rowNum++);
                    if (rowNum == 1) {
                        if (groupings.size() > 0) {
                            for (Map.Entry<String, String> group : groupings.entrySet()) {
                                Cell cell = row.createCell(columnNum++);
                                cell.setCellValue(group.getValue());
                                sheet.setColumnWidth(cell.getColumnIndex(), GROUPING_COLUMN_WIDTH);
                            }
                        } else {
                            row.createCell(columnNum++);
                        }
                        for (String columnName : columnNames) {
                            Cell cell = row.createCell(columnNum++);
                            cell.setCellValue(columnName);
                            cell.setCellStyle(numberCellStyle);
                        }
                        columnNum = 0;
                        row = sheet.createRow(rowNum++);
                    }
                    String[] groupValues = line.getKey().split(DELIMITER);
                    if (groupings.size() > 0) {
                        for (int i = 0; i < groupings.size(); i++) {
                            Cell cell = row.createCell(columnNum++);
                            if (i == groupValues.length - 1) {
                                cell.setCellValue(groupValues[i]);
                            }
                        }
                    } else {
                        row.createCell(columnNum++).setCellValue(groupValues[0]);
                    }
                    for (String columnName : columnNames) {
                        Cell cell = row.createCell(columnNum++);
                        Float time = line.getValue().get(columnName);
                        if (time != null && time.floatValue() != 0) {
                            cell.setCellValue(String.format("%.2f", time));
                            cell.setCellStyle(numberCellStyle);
                            sheet.setColumnWidth(cell.getColumnIndex(), TIME_COLUMN_WIDTH);
                        }
                    }
                }
            }
            try {
                filePath = filePath.replaceAll(REGEXP_NOW, FORMAT_TIMESTAMP.format(new Date()));
                if (debug && !Strings.isNullOrEmpty(excelFile)) {
                    try (OutputStream os = new FileOutputStream(filePath)) {
                        wb.write(os);
                    }
                }
                if (resultDef != null) {
                    List<FileVariable> result = Lists.newArrayList();
                    FileVariableImpl fileVariable = new FileVariableImpl(new File(filePath).getName(),
                            wb instanceof XSSFWorkbook ? MediaType.OOXML_SHEET.toString() : MediaType.MICROSOFT_EXCEL.toString());
                    try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
                        wb.write(os);
                        fileVariable.setData(os.toByteArray());
                    }
                    result.add(fileVariable);
                    return result;
                }
            } finally {
                wb.close();
            }
            return null;
        }

    }

}
