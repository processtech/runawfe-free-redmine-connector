package ru.runa.wfe.redmine.chat;

import com.taskadapter.redmineapi.AttachmentManager;
import com.taskadapter.redmineapi.IssueManager;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.RedmineManager;
import com.taskadapter.redmineapi.bean.Issue;
import com.taskadapter.redmineapi.bean.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.runa.wfe.chat.ChatListener;
import ru.runa.wfe.chat.dto.ChatMessageFileDetailDto;
import ru.runa.wfe.chat.dto.WfChatMessageBroadcast;
import ru.runa.wfe.chat.dto.broadcast.MessageAddedBroadcast;
import ru.runa.wfe.chat.dto.broadcast.MessageDeletedBroadcast;
import ru.runa.wfe.chat.dto.broadcast.MessageEditedBroadcast;
import ru.runa.wfe.commons.SystemProperties;
import ru.runa.wfe.definition.dao.ProcessDefinitionLoader;
import ru.runa.wfe.execution.ExecutionContext;
import ru.runa.wfe.execution.Process;
import ru.runa.wfe.execution.dao.ProcessDao;
import ru.runa.wfe.lang.ParsedProcessDefinition;

@Component
public class RedmineChatListener implements ChatListener {
    private static final Logger log = LoggerFactory.getLogger(RedmineChatListener.class);

    @Autowired
    private ProcessDao processDao;

    @Autowired
    private RedmineManager redmineManager;

    @Autowired
    private ProcessDefinitionLoader processDefinitionLoader;

    @Transactional(readOnly = true)
    @Override
    @Async
    public void onCreate(WfChatMessageBroadcast<MessageAddedBroadcast> wfChatMessageBroadcast) {
        try {
            writeMessageToRedmine(wfChatMessageBroadcast);
        } catch (Exception ex) {
            long messageId = wfChatMessageBroadcast.getBroadcast().getId();
            log.error("Error sending a message to Redmine. Message id: " + messageId, ex);
        }
    }

    private void writeMessageToRedmine(WfChatMessageBroadcast<MessageAddedBroadcast> wfChatMessageBroadcast)
            throws RedmineException, IOException {
        String username = wfChatMessageBroadcast.getBroadcast().getAuthor().getName();
        Long issueId = getIssueId(wfChatMessageBroadcast.getBroadcast().getProcessId());
        if (issueId == null) {
            return;
        }
        if (!userExists(username)) {
            log.warn("The user {} is unknonwn to redmine, ignoring message", username);
            return;
        }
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
        Process<?> process = processDao.get(processId);
        ParsedProcessDefinition processDefinition = processDefinitionLoader.getDefinition(process);
        ExecutionContext executionContext = new ExecutionContext(processDefinition, process);
        return (Long) executionContext.getVariableValue("Задача.issueById.id");
    }

    @Override
    public void onEdit(WfChatMessageBroadcast<MessageEditedBroadcast> wfChatMessageBroadcast) {
        // redmine doesn't have edit comment api
    }

    @Override
    public void onDelete(WfChatMessageBroadcast<MessageDeletedBroadcast> wfChatMessageBroadcast) {
        // redmine doesn't have delete comment api
    }
}
