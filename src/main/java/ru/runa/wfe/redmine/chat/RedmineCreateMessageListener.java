package ru.runa.wfe.redmine.chat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.taskadapter.redmineapi.AttachmentManager;
import com.taskadapter.redmineapi.IssueManager;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.bean.Issue;
import com.taskadapter.redmineapi.bean.User;
import ru.runa.wfe.chat.dto.ChatMessageFileDetailDto;
import ru.runa.wfe.chat.dto.WfChatMessageBroadcast;
import ru.runa.wfe.chat.dto.broadcast.MessageAddedBroadcast;
import ru.runa.wfe.chat.listener.CreateMessageListener;
import ru.runa.wfe.commons.SystemProperties;
import ru.runa.wfe.definition.dao.ProcessDefinitionLoader;
import ru.runa.wfe.execution.ExecutionContext;
import ru.runa.wfe.execution.Process;
import ru.runa.wfe.execution.dao.ProcessDao;
import ru.runa.wfe.lang.ProcessDefinition;

@Component
public class RedmineCreateMessageListener implements CreateMessageListener {
    private static final Logger log = LoggerFactory.getLogger(RedmineCreateMessageListener.class);

    @Autowired
    private ProcessDao processDao;

    @Autowired
    private RedmineManager redmineManager;

    @Autowired
    private ProcessDefinitionLoader processDefinitionLoader;

    @Transactional(readOnly = true)
    @Override
    public void onAction(WfChatMessageBroadcast<MessageAddedBroadcast> wfChatMessageBroadcast) {
        try {
            writeMessageToRedmine(wfChatMessageBroadcast);
        } catch (RedmineException | IOException ex) {
            long messageId = wfChatMessageBroadcast.getBroadcast().getId();
            log.error("Error sending a message to Redmine. Message id: " + messageId, ex);
        }
    }

    private void writeMessageToRedmine(WfChatMessageBroadcast<MessageAddedBroadcast> wfChatMessageBroadcast)
            throws RedmineException, IOException {
        String username = wfChatMessageBroadcast.getBroadcast().getAuthor().getName();
        if (!userExists(username)) {
            log.warn("The user {} is unknonwn to redmine, ignoring message", username);
            return;
        }
        Long issueId = getIssueId(wfChatMessageBroadcast.getBroadcast().getProcessId());
        IssueManager issueManager = redmineManager.getIssueManager();
        AttachmentManager attachmentManager = redmineManager.getAttachmentManager();
        Issue issue = issueManager.getIssueById(issueId.intValue());
        for (ChatMessageFileDetailDto fileDetails : wfChatMessageBroadcast.getBroadcast().getFiles()) {
            Path path = Paths.get(SystemProperties.getChatFileStoragePath() + "/" + fileDetails.getUuid());
            issue.addAttachment(attachmentManager.uploadAttachment(fileDetails.getName(), "application/binary", Files.readAllBytes(path)));
        }
        issue.setNotes(wfChatMessageBroadcast.getBroadcast().getText());
        redmineManager.setOnBehalfOfUser(username);
        issueManager.update(issue);
    }

    private boolean userExists(String username) throws RedmineException {
        for (User user : redmineManager.getUserManager().getUsers()) {
            if (user.getLogin().equals(username)) {
                return true;
            }
        }
        return false;
    }

    private Long getIssueId(Long processId) {
        Process process = processDao.get(processId);
        ProcessDefinition processDefinition = processDefinitionLoader.getDefinition(process);
        ExecutionContext executionContext = new ExecutionContext(processDefinition, process);
        return (Long) executionContext.getVariableValue("Задача.issueById.id");
    }
}
