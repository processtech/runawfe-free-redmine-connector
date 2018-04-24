package ru.runa.wfe.redmine;

import com.google.common.collect.Sets;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.bean.Issue;
import java.util.Arrays;
import java.util.Set;
import ru.runa.wfe.extension.handler.HandlerData;

public class UpdateIssueHandler extends AbstractCRUDRedmineHandler {

    @Override
    protected void executeIssueAction(HandlerData handlerData) throws RedmineException {
        Issue issue = getIssueFromDB(issueMap);
        String notes = handlerData.getInputParamValue(PARAM_NOTES);
        String issueFieldsList = handlerData.getInputParamValue(PARAM_ISSUE_FIELDS);

        issue.setNotes(notes);

        Set<String> varNames;

        if (issueFieldsList != null) {
            String[] fieldsToUpdate = issueFieldsList.split(",");
            varNames = Sets.newHashSet(Arrays.asList(fieldsToUpdate));
        } else {
            varNames = Sets.newHashSet();
        }

        Set<IssueFieldType> fieldsToPoppulate = Sets.newHashSet();
        for (IssueFieldType issueFieldType : IssueFieldType.values()) {
            if (varNames.isEmpty() || varNames.contains(issueFieldType.getVarName())) {
                fieldsToPoppulate.add(issueFieldType);
            }
        }

        poppulateIssue(issue, issueMap, fieldsToPoppulate);
        redmineManager.setOnBehalfOfUser(getRedmineUser());
        redmineManager.getIssueManager().update(issue);
        redmineManager.setOnBehalfOfUser(null);
    }

}
