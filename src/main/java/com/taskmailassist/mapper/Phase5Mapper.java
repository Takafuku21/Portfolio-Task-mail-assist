package com.taskmailassist.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface Phase5Mapper {
    @Select("SELECT id FROM message_drafts WHERE workspace_id=#{ws} AND id=#{id} FOR UPDATE")
    String lockDraft(String ws,String id);
    @Select("SELECT COUNT(*) FROM message_attachments WHERE workspace_id=#{ws} AND draft_id=#{id}")
    int attachmentCount(String ws,String id);
    @Select("SELECT payload_json FROM message_drafts WHERE workspace_id=#{ws} AND id=#{id}")
    String draftPayload(String ws,String id);
    @Select("SELECT COUNT(*) FROM phase5_workspace_init WHERE workspace_id=#{ws}") int initialized(@Param("ws") String ws);
    @Insert("INSERT INTO phase5_workspace_init(workspace_id) VALUES(#{ws})") int markInitialized(@Param("ws") String ws);
    @Select("SELECT id, workspace_id AS workspaceId, name, name_en AS nameEn, position FROM contact_categories WHERE workspace_id=#{ws} ORDER BY position,name")
    List<Map<String,Object>> categories(String ws);
    @Insert("INSERT INTO contact_categories(id,workspace_id,name,name_en,position) VALUES(#{id},#{ws},#{name},#{nameEn},#{position})") int addCategory(Map<String,Object> p);
    @Update("UPDATE contact_categories SET name=#{name},name_en=#{nameEn},position=#{position} WHERE id=#{id} AND workspace_id=#{ws}") int updateCategory(Map<String,Object> p);
    @Delete("DELETE FROM contact_categories WHERE id=#{id} AND workspace_id=#{ws}") int deleteCategory(@Param("ws") String ws,@Param("id") String id);
    @Select("SELECT COUNT(*) FROM contact_categories WHERE id=#{id} AND workspace_id=#{ws}") int hasCategory(@Param("ws") String ws,@Param("id") String id);

    @Select("SELECT id,workspace_id AS workspaceId,category_id AS categoryId,company_code AS companyCode,company_name AS companyName,contact_name AS contactName,email,favorite,position,image_data AS imageData,payload_json AS payloadJson,created_at AS createdAt,updated_at AS updatedAt FROM contacts WHERE workspace_id=#{ws} ORDER BY favorite DESC,position,company_name")
    List<Map<String,Object>> contacts(String ws);
    @Select("SELECT id,workspace_id AS workspaceId,category_id AS categoryId,company_code AS companyCode,company_name AS companyName,contact_name AS contactName,email,favorite,position,image_data AS imageData,payload_json AS payloadJson,created_at AS createdAt,updated_at AS updatedAt FROM contacts WHERE workspace_id=#{ws} AND id=#{id}") Map<String,Object> contact(@Param("ws") String ws,@Param("id") String id);
    @Insert("INSERT INTO contacts(id,workspace_id,category_id,company_code,company_name,contact_name,email,favorite,position,image_data,payload_json) VALUES(#{id},#{ws},#{categoryId},#{companyCode},#{companyName},#{contactName},#{email},#{favorite},#{position},#{imageData},#{payload})") int addContact(Map<String,Object> p);
    @Update("UPDATE contacts SET category_id=#{categoryId},company_code=#{companyCode},company_name=#{companyName},contact_name=#{contactName},email=#{email},favorite=#{favorite},position=#{position},image_data=#{imageData},payload_json=#{payload},updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int updateContact(Map<String,Object> p);
    @Delete("DELETE FROM contacts WHERE workspace_id=#{ws} AND id=#{id}") int deleteContact(@Param("ws") String ws,@Param("id") String id);
    @Select("SELECT COUNT(*) FROM contacts WHERE workspace_id=#{ws} AND id=#{id}") int hasContact(@Param("ws") String ws,@Param("id") String id);

    @Select("SELECT workspace_id AS workspaceId,contact_id AS contactId,product_key AS productKey,source_column_id AS sourceColumnId FROM contact_product_mappings WHERE workspace_id=#{ws} ORDER BY product_key") List<Map<String,Object>> mappings(String ws);
    @Insert("MERGE INTO contact_product_mappings(workspace_id,contact_id,product_key,source_column_id) KEY(workspace_id,contact_id,product_key) VALUES(#{ws},#{contactId},#{productKey},#{sourceColumnId})") int putMapping(Map<String,Object> p);
    @Delete("DELETE FROM contact_product_mappings WHERE workspace_id=#{ws} AND contact_id=#{contactId} AND product_key=#{productKey}") int deleteMapping(Map<String,Object> p);

    @Select("SELECT id,workspace_id AS workspaceId,name,category,language,kind,favorite,position,payload_json AS payloadJson,created_at AS createdAt,updated_at AS updatedAt FROM message_templates WHERE workspace_id=#{ws} ORDER BY favorite DESC,position,name") List<Map<String,Object>> templates(String ws);
    @Select("SELECT id FROM message_templates WHERE workspace_id=#{ws} AND id=#{id}") String hasTemplate(@Param("ws") String ws,@Param("id") String id);
    @Insert("INSERT INTO message_templates(id,workspace_id,name,category,language,kind,favorite,position,payload_json) VALUES(#{id},#{ws},#{name},#{category},#{language},#{kind},#{favorite},#{position},#{payload})") int addTemplate(Map<String,Object> p);
    @Update("UPDATE message_templates SET name=#{name},category=#{category},language=#{language},kind=#{kind},favorite=#{favorite},position=#{position},payload_json=#{payload},updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int updateTemplate(Map<String,Object> p);
    @Delete("DELETE FROM message_templates WHERE workspace_id=#{ws} AND id=#{id}") int deleteTemplate(@Param("ws") String ws,@Param("id") String id);

    @Select("SELECT id,workspace_id AS workspaceId,template_id AS templateId,recipient_id AS recipientId,subject,body,language,status,task_ids_json AS taskIdsJson,payload_json AS payloadJson,created_at AS createdAt,updated_at AS updatedAt FROM message_drafts WHERE workspace_id=#{ws} ORDER BY updated_at DESC") List<Map<String,Object>> drafts(String ws);
    @Select("SELECT id FROM message_drafts WHERE workspace_id=#{ws} AND id=#{id}") String hasDraft(@Param("ws") String ws,@Param("id") String id);
    @Insert("INSERT INTO message_drafts(id,workspace_id,template_id,recipient_id,subject,body,language,status,task_ids_json,payload_json) VALUES(#{id},#{ws},#{templateId},#{recipientId},#{subject},#{body},#{language},#{status},#{taskIds},#{payload})") int addDraft(Map<String,Object> p);
    @Update("UPDATE message_drafts SET template_id=#{templateId},recipient_id=#{recipientId},subject=#{subject},body=#{body},language=#{language},status=#{status},task_ids_json=#{taskIds},payload_json=#{payload},updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int updateDraft(Map<String,Object> p);
    @Delete("DELETE FROM message_drafts WHERE workspace_id=#{ws} AND id=#{id}") int deleteDraft(@Param("ws") String ws,@Param("id") String id);
}
