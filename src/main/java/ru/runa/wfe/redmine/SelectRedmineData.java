package ru.runa.wfe.redmine;

import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.RedmineManagerFactory;
import com.taskadapter.redmineapi.bean.CustomFieldDefinition;
import com.taskadapter.redmineapi.bean.IssuePriority;
import com.taskadapter.redmineapi.bean.IssueStatus;
import com.taskadapter.redmineapi.bean.Project;
import com.taskadapter.redmineapi.bean.TimeEntryActivity;
import com.taskadapter.redmineapi.bean.Tracker;
import com.taskadapter.redmineapi.bean.User;
import com.taskadapter.redmineapi.bean.Version;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import ru.runa.wfe.commons.ftl.FormComponent;
import ru.runa.wfe.var.UserType;
import ru.runa.wfe.var.UserTypeMap;

public class SelectRedmineData extends FormComponent {

    private static final long serialVersionUID = 1L;

    private static final String REDMINE_CONFIG = "RedmineConfig";
    private static final String REDMINE_API_ACCESS_KEY = "redmineApiAccessKey";
    private static final String REDMINE_URL = "redmineUrl";
    private static final String CUSTOM_FIELD_COMPLEXITY = "Сложность";
    private static final String ATTR_PROJECT_ID = "projectId";

    @Override
    protected Object renderRequest() throws Exception {
        UserTypeMap config = getParameterVariableValue(UserTypeMap.class, 0, null);
        if (config == null) {
            UserType configUserType = variableProvider.getUserType(REDMINE_CONFIG);
            config = new UserTypeMap(configUserType);
        }
        RedmineManager redmineManager = RedmineManagerFactory.createWithApiKey((String) config.get(REDMINE_URL), (String) config.get(REDMINE_API_ACCESS_KEY));
        String resultVariableName = getParameterAsString(2);
        String dataType = getParameterAsString(1);
        boolean identifier = dataType.endsWith("Identifier");
        switch (dataType) {
        case "userIdentifier":
        case "userName":
        case "userLogin":
            List<User> userList = redmineManager.getUserManager().getUsers();
            return select(resultVariableName, userList.stream().map(new Function<User, Option>() {

                @Override
                public Option apply(User user) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return dataType.endsWith("Login") ? user.getLogin() : identifier ? user.getId().toString() : user.getFullName();
                        }

                        @Override
                        public String getLabel() {
                            return user.getFullName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "projectIdentifier":
        case "projectName":
            List<Project> projectList = redmineManager.getProjectManager().getProjects();
            return select(resultVariableName, projectList.stream().map(new Function<Project, Option>() {

                @Override
                public Option apply(Project project) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return identifier ? project.getId().toString() : project.getName();
                        }

                        @Override
                        public String getLabel() {
                            return project.getName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "trackerIdentifier":
        case "trackerName":
            List<Tracker> trackerList = redmineManager.getIssueManager().getTrackers();
            return select(resultVariableName, trackerList.stream().map(new Function<Tracker, Option>() {

                @Override
                public Option apply(Tracker tracker) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return identifier ? tracker.getId().toString() : tracker.getName();
                        }

                        @Override
                        public String getLabel() {
                            return tracker.getName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "statusIdentifier":
        case "statusName":
            List<IssueStatus> statusList = redmineManager.getIssueManager().getStatuses();
            return select(resultVariableName, statusList.stream().map(new Function<IssueStatus, Option>() {

                @Override
                public Option apply(IssueStatus status) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return identifier ? status.getId().toString() : status.getName();
                        }

                        @Override
                        public String getLabel() {
                            return status.getName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "priorityIdentifier":
        case "priorityName":
            List<IssuePriority> priorityList = redmineManager.getIssueManager().getIssuePriorities();
            return select(resultVariableName, priorityList.stream().map(new Function<IssuePriority, Option>() {

                @Override
                public Option apply(IssuePriority priority) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return identifier ? priority.getId().toString() : priority.getName();
                        }

                        @Override
                        public String getLabel() {
                            return priority.getName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "timeEntryActivityIdentifier":
        case "timeEntryActivityName":
            List<TimeEntryActivity> activityList = redmineManager.getTimeEntryManager().getTimeEntryActivities();
            return select(resultVariableName, activityList.stream().map(new Function<TimeEntryActivity, Option>() {

                @Override
                public Option apply(TimeEntryActivity activity) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return identifier ? activity.getId().toString() : activity.getName();
                        }

                        @Override
                        public String getLabel() {
                            return activity.getName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "version":
            UserType userType = variableProvider.getUserType(resultVariableName);
            int projectId = ((Long) userType.getAttribute(ATTR_PROJECT_ID).getDefaultValue()).intValue();
            UserTypeMap result = getParameterVariableValue(UserTypeMap.class, 2, null);
            if (result != null) {
                projectId = ((Long) result.get(ATTR_PROJECT_ID)).intValue();
            }
            List<Version> versionList = redmineManager.getProjectManager().getVersions(projectId);
            return select(resultVariableName + ".version", versionList.stream().map(new Function<Version, Option>() {

                @Override
                public Option apply(Version version) {
                    return new Option() {

                        @Override
                        public String getValue() {
                            return version.getName();
                        }

                        @Override
                        public String getLabel() {
                            return version.getName();
                        }

                    };
                }
            }).collect(Collectors.toList()));
        case "complexity":
            for (CustomFieldDefinition def : redmineManager.getCustomFieldManager().getCustomFieldDefinitions()) {
                if (CUSTOM_FIELD_COMPLEXITY.equals(def.getName())) {
                    return select(resultVariableName, def.getPossibleValues().stream().map(new Function<String, Option>() {

                        @Override
                        public Option apply(String complexity) {
                            return new Option() {

                                @Override
                                public String getValue() {
                                    return getLabel();
                                }

                                @Override
                                public String getLabel() {
                                    return complexity;
                                }

                            };
                        }
                    }).collect(Collectors.toList()));
                }
            }
            return "No custom field " + CUSTOM_FIELD_COMPLEXITY;
        default:
            return "Unknown data type";
        }
    }

    private String select(String variableName, List<Option> options) {
        Object selectedValue = variableProvider.getValue(Object.class, variableName);
        StringBuffer html = new StringBuffer();
        html.append("<select name=\"").append(variableName).append("\">");
        html.append("<option value=\"\"> ------------------------- </option>");
        for (Option option : options) {
            html.append("<option value=\"").append(option.getValue()).append("\"");
            if (selectedValue != null && option.getValue().equals(selectedValue.toString())) {
                html.append(" selected=\"true\"");
            }
            html.append(">").append(option.getLabel()).append("</option>");
        }
        html.append("</select>");
        return html.toString();
    }

    private static interface Option {

        String getValue();

        String getLabel();

    }

}
