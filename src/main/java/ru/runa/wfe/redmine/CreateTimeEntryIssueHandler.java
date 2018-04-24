package ru.runa.wfe.redmine;

import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.TimeEntryManager;
import com.taskadapter.redmineapi.bean.TimeEntry;
import com.taskadapter.redmineapi.bean.TimeEntryFactory;
import java.util.Objects;
import ru.runa.wfe.commons.TypeConversionUtil;
import ru.runa.wfe.extension.handler.HandlerData;

public class CreateTimeEntryIssueHandler extends AbstractCRUDRedmineHandler {

    private TimeEntry addTimeEntry(int issueId, String userName, Integer activityId, String comment, float hours) throws RedmineException {
        Objects.requireNonNull(redmineManager);
        Objects.requireNonNull(userName);
        Objects.requireNonNull(activityId);
        Objects.requireNonNull(comment);

        TimeEntryManager timeEntryManager = redmineManager.getTimeEntryManager();
        TimeEntry entry = TimeEntryFactory.create();

        entry.setUserName(userName);
        entry.setHours(hours);
        entry.setIssueId(issueId);
        entry.setActivityId(activityId);
        entry.setComment(comment);

        redmineManager.setOnBehalfOfUser(getRedmineUser());
        entry = timeEntryManager.createTimeEntry(entry);
        redmineManager.setOnBehalfOfUser(null);
        return entry;
    }

    @Override
    protected void executeIssueAction(HandlerData handlerData) throws RedmineException {
        Objects.requireNonNull(handlerData);

        String comment = (String) handlerData.getInputParamValueNotNull(PARAM_COMMENT);
        Float hours = TypeConversionUtil.convertTo(Float.class, handlerData.getInputParamValueNotNull(PARAM_HOURS));
        Integer activityId = TypeConversionUtil.convertTo(Integer.class, handlerData.getInputParamValueNotNull(PARAM_ACTIVITY_TYPE));

        addTimeEntry(getIssueId(), redmineUser, activityId, comment, hours);
    }
}
