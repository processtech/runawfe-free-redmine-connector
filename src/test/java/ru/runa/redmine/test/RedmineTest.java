package ru.runa.redmine.test;

import java.util.List;

import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.RedmineManagerFactory;
import com.taskadapter.redmineapi.bean.Issue;

import ru.runa.wfe.redmine.RedmineProperties;

public class RedmineTest {

    public static void main(String[] args) {
        String uri = RedmineProperties.getRedmineURL();
        String apiAccessKey = RedmineProperties.getRedmineApiKey();
        String projectKey = "test";
        Integer queryId = null; // any

        RedmineManager mgr = RedmineManagerFactory.createWithApiKey(uri, apiAccessKey);
        mgr.setOnBehalfOfUser("tarwirdur");
        List<Issue> issues;
        try {
            issues = mgr.getIssueManager().getIssues(projectKey, queryId);
            for (Issue issue : issues) {
                System.out.println(issue.toString());
            }
        } catch (RedmineException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
    }

}
