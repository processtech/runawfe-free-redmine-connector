package ru.runa.wfe.redmine;

import java.util.Objects;

import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.TimeEntryManager;

import com.taskadapter.redmineapi.bean.Issue;
import com.taskadapter.redmineapi.bean.TimeEntry;
import com.taskadapter.redmineapi.bean.TimeEntryFactory;

import ru.runa.wfe.extension.handler.HandlerData;

public class CreateTimeEntryIssueHandler extends AbstractCRUDRedmineHandler {

    private TimeEntry addTimeEntry(
        int issueId, 
        String userName,
        ActivityType activityType,
        String comment,
        float hours) 
            throws RedmineException {
        Objects.requireNonNull(redmineManager);
        Objects.requireNonNull(userName);
        Objects.requireNonNull(activityType);
        Objects.requireNonNull(comment);

        TimeEntry res = null;
        int activityId = ActivityMap.getType(activityType);   
        TimeEntryManager timeEntryManager = redmineManager.getTimeEntryManager();
        TimeEntry entry = TimeEntryFactory.create();
            
        entry.setUserName(userName);
        entry.setHours(hours);
        entry.setIssueId(issueId);
        entry.setActivityId(activityId);
        entry.setComment(comment);
            
        return timeEntryManager.createTimeEntry(entry);
    }
	
    @Override
    protected void executeIssueAction(HandlerData handlerData) throws RedmineException {
        Objects.requireNonNull(handlerData);

        Issue issue = getIssueFromDB(issueMap);
        String comment = (String)handlerData.getInputParamValueNotNull(PARAM_COMMENT);
        float hours = (Float)handlerData.getInputParamValueNotNull(PARAM_HOURS);
        String activityType = (String)handlerData.getInputParamValueNotNull(PARAM_ACTIVITY_TYPE);

        addTimeEntry(issue.getId(), redmineUser, ActivityType.valueOf(activityType), comment, hours); 
    }
}
