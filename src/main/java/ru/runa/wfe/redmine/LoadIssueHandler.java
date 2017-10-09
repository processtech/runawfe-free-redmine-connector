package ru.runa.wfe.redmine;

import java.util.Arrays;
import java.util.Set;

import com.google.common.collect.Sets;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.bean.Issue;

import ru.runa.wfe.extension.handler.HandlerData;

public class LoadIssueHandler extends AbstractCRUDRedmineHandler {

    @Override
    protected void executeIssueAction(HandlerData handlerData) throws RedmineException {
        Issue issue = getIssueFromDB(issueMap);
        String issueFieldsList = handlerData.getInputParamValue(PARAM_ISSUE_FIELDS);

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

        poppulateIssueMap(issue, issueMap, fieldsToPoppulate);
        handlerData.setOutputParam(PARAM_ISSUE, issueMap);
    }

}
