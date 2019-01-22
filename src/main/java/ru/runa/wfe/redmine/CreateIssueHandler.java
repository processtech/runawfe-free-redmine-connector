package ru.runa.wfe.redmine;

import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.bean.Issue;
import ru.runa.wfe.extension.handler.HandlerData;

public class CreateIssueHandler extends AbstractCrudRedmineHandler {

    @Override
    protected void executeIssueAction(HandlerData handlerData) throws RedmineException {
        Issue issue = createIssue(issueMap);
        redmineManager.setOnBehalfOfUser(getRedmineUser());
        issue = redmineManager.getIssueManager().createIssue(issue);
        redmineManager.setOnBehalfOfUser(null);
        handlerData.setOutputParam(PARAM_ID, issue.getId());
    }

}
