package com.taskmailassist.mapper;

import org.apache.ibatis.annotations.*;
import java.util.*;

@Mapper
public interface DocumentMapper {
    @Select("SELECT id FROM workspaces WHERE id=#{ws} FOR UPDATE") String lock(String ws);
    @Select("SELECT COUNT(*) FROM workspaces w JOIN app_users u ON u.id=w.owner_user_id WHERE w.id=#{ws} AND u.role='DEMO'")
    int demoOwned(String ws);
    @Select("SELECT id,name FROM document_categories WHERE workspace_id=#{ws} ORDER BY name") List<Map<String,Object>> categories(String ws);
    @Insert("INSERT INTO document_categories VALUES(#{ws},#{id},#{name})") void addCategory(String ws,String id,String name);
    @Update("UPDATE document_categories SET name=#{name} WHERE workspace_id=#{ws} AND id=#{id}") int renameCategory(String ws,String id,String name);
    @Update("UPDATE document_templates SET category=NULL WHERE workspace_id=#{ws} AND category=#{id}") void clearCategory(String ws,String id);
    @Delete("DELETE FROM document_categories WHERE workspace_id=#{ws} AND id=#{id}") void deleteCategory(String ws,String id);
    @Select("SELECT id,name,category,language,favorite,position,version,created_at,updated_at FROM document_templates WHERE workspace_id=#{ws} AND deleted=false ORDER BY favorite DESC,position,name") List<Map<String,Object>> templates(String ws);
    @Select("SELECT version FROM document_templates WHERE workspace_id=#{ws} AND id=#{id} AND deleted=false") Integer version(String ws,String id);
    @Select("SELECT COUNT(*) FROM document_templates WHERE workspace_id=#{ws} AND id=#{id}") int ever(String ws,String id);
    @Insert("INSERT INTO document_templates(workspace_id,id,name,category,language,favorite,position,version) VALUES(#{ws},#{id},#{s.name},#{s.category},#{s.language},#{s.favorite},#{s.position},1)") void create(String ws,String id,com.taskmailassist.model.DocumentSpec s);
    @Update("UPDATE document_templates SET name=#{s.name},category=#{s.category},language=#{s.language},favorite=#{s.favorite},position=#{s.position},version=version+1,updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") void edit(String ws,String id,com.taskmailassist.model.DocumentSpec s);
    @Update("UPDATE document_templates SET deleted=true WHERE workspace_id=#{ws} AND id=#{id}") void remove(String ws,String id);
    @Insert("INSERT INTO document_template_versions VALUES(#{ws},#{id},#{v},#{config},#{format},#{bytes})") void revision(String ws,String id,int v,String config,String format,byte[] bytes);
    @Select("SELECT format,config,content FROM document_template_versions WHERE workspace_id=#{ws} AND template_id=#{id} AND version=#{v}") Map<String,Object> revisionAt(String ws,String id,int v);
    @Select("SELECT id,template_id,version,filename,doc_number,format,size_bytes,recipient,status,created_at,updated_at FROM generated_documents WHERE workspace_id=#{ws} ORDER BY created_at DESC") List<Map<String,Object>> history(String ws);
    @Select("SELECT filename,format,content FROM generated_documents WHERE workspace_id=#{ws} AND id=#{id}") Map<String,Object> download(String ws,String id);
    @Insert("INSERT INTO generated_documents(workspace_id,id,template_id,version,doc_number,filename,format,size_bytes,recipient,snapshot,content,status) SELECT workspace_id,#{copy},template_id,version,NULL,#{name},format,size_bytes,recipient,snapshot,content,'copy' FROM generated_documents WHERE workspace_id=#{ws} AND id=#{id}") int copyDocument(String ws,String id,String copy,String name);
    @Select("SELECT snapshot FROM generated_documents WHERE workspace_id=#{ws} AND id=#{id}") String snapshot(String ws,String id);
    @Insert("INSERT INTO generated_documents(workspace_id,id,template_id,version,doc_number,filename,format,size_bytes,recipient,snapshot,content) VALUES(#{ws},#{id},#{template},#{version},#{number},#{name},#{format},#{size},#{recipient},#{snapshot},#{bytes})") void store(Map<String,Object> row);
    @Update("UPDATE generated_documents SET status='archived',updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int archive(String ws,String id);
    @Delete("DELETE FROM generated_documents WHERE workspace_id=#{ws} AND id=#{id}") int delete(String ws,String id);
    @Select("SELECT recipient_id FROM message_drafts WHERE workspace_id=#{ws} AND id=#{draft} FOR UPDATE") String draftRecipient(String ws,String draft);
    @Select("SELECT recipient FROM generated_documents WHERE workspace_id=#{ws} AND id=#{id}") String recipient(String ws,String id);
    @Select("SELECT g.id,g.filename,g.size_bytes FROM message_attachments a JOIN generated_documents g ON g.workspace_id=a.workspace_id AND g.id=a.document_id WHERE a.workspace_id=#{ws} AND draft_id=#{draft}") List<Map<String,Object>> attachments(String ws,String draft);
    @Select("SELECT g.id,g.filename,g.format,g.size_bytes AS \"sizeBytes\",g.content FROM message_attachments a JOIN generated_documents g ON g.workspace_id=a.workspace_id AND g.id=a.document_id WHERE a.workspace_id=#{ws} AND a.draft_id=#{draft} ORDER BY g.created_at") List<Map<String,Object>> attachmentFiles(@Param("ws")String ws,@Param("draft")String draft);
    @Insert("INSERT INTO message_attachments VALUES(#{ws},#{draft},#{id})") void attach(String ws,String draft,String id);
    @Delete("DELETE FROM message_attachments WHERE workspace_id=#{ws} AND draft_id=#{draft} AND document_id=#{id}") void detach(String ws,String draft,String id);
}
