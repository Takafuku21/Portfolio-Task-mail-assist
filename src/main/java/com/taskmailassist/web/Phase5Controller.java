package com.taskmailassist.web;

import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.taskmailassist.service.Phase5Service;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/phase5")
public class Phase5Controller {
 private final Phase5Service service;
 public Phase5Controller(Phase5Service service){this.service=service;}
 @GetMapping("/categories") public List<Map<String,Object>> categories(@PathVariable String workspaceId){return service.categories(workspaceId);}
 @PostMapping("/categories") public Map<String,Object> saveCategory(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.saveCategory(workspaceId,body);}
 @PutMapping("/categories/{id}") public Map<String,Object> updateCategory(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){body.put("id",id);return service.saveCategory(workspaceId,body);}
 @DeleteMapping("/categories/{id}") public ResponseEntity<Void> deleteCategory(@PathVariable String workspaceId,@PathVariable String id){service.deleteCategory(workspaceId,id);return ResponseEntity.noContent().build();}
 @GetMapping("/contacts") public List<Map<String,Object>> contacts(@PathVariable String workspaceId,@RequestParam(required=false)String search,@RequestParam(required=false)String category){return service.contacts(workspaceId,search,category);}
 @GetMapping("/contacts/{id}") public Map<String,Object> contact(@PathVariable String workspaceId,@PathVariable String id){return service.contact(workspaceId,id);}
 @PostMapping("/contacts") public Map<String,Object> createContact(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.saveContact(workspaceId,"",body);}
 @PutMapping("/contacts/{id}") public Map<String,Object> updateContact(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){return service.saveContact(workspaceId,id,body);}
 @PostMapping("/contacts/{id}/duplicate") public Map<String,Object> duplicateContact(@PathVariable String workspaceId,@PathVariable String id){Map<String,Object> copy=new java.util.LinkedHashMap<>(service.contact(workspaceId,id));copy.remove("id");copy.remove("data");copy.remove("warnings");copy.put("companyName",copy.get("companyName").toString()+" (copy)");copy.put("favorite",false);return service.saveContact(workspaceId,"",copy);}
 @DeleteMapping("/contacts/{id}") public ResponseEntity<Void> deleteContact(@PathVariable String workspaceId,@PathVariable String id){service.deleteContact(workspaceId,id);return ResponseEntity.noContent().build();}
 @GetMapping("/mappings") public List<Map<String,Object>> mappings(@PathVariable String workspaceId){return service.mappings(workspaceId);}
 @GetMapping("/mappings/resolve") public List<Map<String,Object>> resolveMappings(@PathVariable String workspaceId,@RequestParam String columnId,@RequestParam String value){return service.resolveMappings(workspaceId,columnId,value);}
 @PostMapping("/mappings") public ResponseEntity<Void> saveMapping(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){service.saveMapping(workspaceId,body);return ResponseEntity.noContent().build();}
 @DeleteMapping("/mappings") public ResponseEntity<Void> deleteMapping(@PathVariable String workspaceId,@RequestParam String contactId,@RequestParam String productKey){service.deleteMapping(workspaceId,contactId,productKey);return ResponseEntity.noContent().build();}
 @GetMapping("/templates") public List<Map<String,Object>> templates(@PathVariable String workspaceId){return service.templates(workspaceId);}
 @PostMapping("/templates") public Map<String,Object> createTemplate(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.saveTemplate(workspaceId,"",body);}
 @PutMapping("/templates/{id}") public Map<String,Object> updateTemplate(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){return service.saveTemplate(workspaceId,id,body);}
 @PostMapping("/templates/{id}/duplicate") public Map<String,Object> duplicateTemplate(@PathVariable String workspaceId,@PathVariable String id){Map<String,Object> t=service.templates(workspaceId).stream().filter(x->id.equals(x.get("id"))).findFirst().orElseThrow();t=new java.util.LinkedHashMap<>(t);t.remove("id");t.remove("data");t.put("name",t.get("name")+" (copy)");return service.saveTemplate(workspaceId,"",t);}
 @DeleteMapping("/templates/{id}") public ResponseEntity<Void> deleteTemplate(@PathVariable String workspaceId,@PathVariable String id){service.deleteTemplate(workspaceId,id);return ResponseEntity.noContent().build();}
 @PostMapping("/generate") public List<Map<String,Object>> generate(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.generate(workspaceId,body);}
 @GetMapping("/drafts") public List<Map<String,Object>> drafts(@PathVariable String workspaceId){return service.drafts(workspaceId);}
 @PostMapping("/drafts") public Map<String,Object> createDraft(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.saveDraft(workspaceId,"",body);}
 @PutMapping("/drafts/{id}") public Map<String,Object> updateDraft(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){return service.saveDraft(workspaceId,id,body);}
 @PostMapping("/drafts/{id}/duplicate") public Map<String,Object> duplicateDraft(@PathVariable String workspaceId,@PathVariable String id){Map<String,Object> d=service.drafts(workspaceId).stream().filter(x->id.equals(x.get("id"))).findFirst().orElseThrow();d=new java.util.LinkedHashMap<>(d);d.remove("id");d.remove("data");d.put("status","draft");return service.saveDraft(workspaceId,"",d);}
 @DeleteMapping("/drafts/{id}") public ResponseEntity<Void> deleteDraft(@PathVariable String workspaceId,@PathVariable String id){service.deleteDraft(workspaceId,id);return ResponseEntity.noContent().build();}
}
