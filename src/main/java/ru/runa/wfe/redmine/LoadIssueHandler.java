package ru.runa.wfe.redmine;

import java.util.Arrays;
import java.util.Set;

import com.google.common.collect.Sets;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.bean.Issue;

import ru.runa.wfe.extension.handler.HandlerData;

public class LoadIssueHandler extends AbstractCrudRedmineHandler {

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

        Set<IssueFieldType> fieldsToPopulate = Sets.newHashSet();
        for (IssueFieldType issueFieldType : IssueFieldType.values()) {
            if (varNames.isEmpty() || varNames.contains(issueFieldType.getVarName())) {
                fieldsToPopulate.add(issueFieldType);
            }
        }

        populateIssueMap(issue, issueMap, fieldsToPopulate);
        handlerData.setOutputParam(PARAM_ISSUE, issueMap);
    }

}
