package ru.runa.wfe.redmine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.IOException;

import com.taskadapter.redmineapi.AttachmentManager;
import com.taskadapter.redmineapi.Include;
import com.taskadapter.redmineapi.IssueManager;
import com.taskadapter.redmineapi.RedmineException;
import com.taskadapter.redmineapi.bean.Attachment;
import com.taskadapter.redmineapi.bean.Issue;

import ru.runa.wfe.var.UserTypeMap;
import ru.runa.wfe.var.file.IFileVariable;
import ru.runa.wfe.extension.handler.HandlerData;

import com.google.common.base.Throwables;

public class AttachFileIssueHandler extends AbstractCRUDRedmineHandler {

    private void remove(
        Collection<Attachment> colect, 
        AttachmentManager attachmentManager) 
            throws RedmineException {
        RedmineException    tmp = null;
        
        Objects.requireNonNull(attachmentManager);
        Objects.requireNonNull(colect);
        
        for (Attachment attachment : colect) {
            try {
                if (attachment != null)
                    attachmentManager.delete(attachment.getId());
            } catch (RedmineException exc) {
                tmp = exc;
            }
        }
        
        if (tmp != null)
            throw tmp;
    }
	
    private Collection<Attachment> upload(
        Set<IFileVariable> files,
        AttachmentManager attachmentManager) 
            throws RedmineException {
        Objects.requireNonNull(files);
        Objects.requireNonNull(attachmentManager);
		
        Collection<Attachment> res = null;
        Collection<Attachment> tmp = new ArrayList<Attachment>();
        
        try {
            for (IFileVariable elem : files) {
                byte []buffer = elem.getData();
                tmp.add(attachmentManager.uploadAttachment(
                    elem.getName(),
                    "application/ternary", 
                    new ByteArrayInputStream(buffer != null ? buffer : new byte[0]),
                    buffer != null ? buffer.length : 0));
            }

            res = tmp;
            tmp = null;			
        } catch (IOException exc) {
            Throwables.propagate(exc);
        } finally {
            if (tmp != null) {
                remove(tmp, attachmentManager);
                tmp.clear();
            }
        }

        return res;
    }
	
    private void updateIssue(
        Integer issueId, 
        Set<IFileVariable> fileSet) 
            throws RedmineException {
        Objects.requireNonNull(issueId);
        Objects.requireNonNull(fileSet);
        Objects.requireNonNull(redmineManager);
		
        AttachmentManager attachmentManager = redmineManager.getAttachmentManager();
        IssueManager issueManager = redmineManager.getIssueManager();
        Issue issue = issueManager.getIssueById(issueId, Include.attachments);
        Collection<Attachment> collect = upload(fileSet, attachmentManager);
        
        if ((collect != null) && (collect.size() > 0)) {
            issue.addAttachments(collect);
            issueManager.update(issue);
        }
    }

    @Override
    protected void executeIssueAction(HandlerData handlerData) throws RedmineException {
        Objects.requireNonNull(handlerData);

        Issue issue = getIssueFromDB(issueMap);
        UserTypeMap fileMap = (UserTypeMap)handlerData.getInputParamValueNotNull(PARAM_FILES);
        Set<IFileVariable> set = new HashSet<IFileVariable>();
        
        for (Object obj : fileMap.values()) {
            if ((obj != null) && (obj instanceof IFileVariable)) {
                IFileVariable file = (IFileVariable)obj;
                
                if (file.getName() != null)
                    set.add(file);
            }
        }

        updateIssue(issue.getId(), set);
    }
}
