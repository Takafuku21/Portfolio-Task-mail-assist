package com.taskmailassist.web;

import java.util.*;
import org.springframework.web.bind.annotation.*;
import com.taskmailassist.service.Phase7Service;
import lombok.RequiredArgsConstructor;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/workspaces/{workspaceId}/phase7")
public class Phase7Controller {
    private final Phase7Service service;
    @GetMapping("/dashboard") public Object dashboard(@PathVariable String workspaceId){return service.dashboard(workspaceId);}
    @GetMapping("/timers") public Object timers(@PathVariable String workspaceId){return service.timers(workspaceId);}
    @PostMapping("/timers") public Object createTimer(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.createTimer(workspaceId,body);}
    @PostMapping("/timers/{id}/{action}") public Object timerAction(@PathVariable String workspaceId,@PathVariable String id,@PathVariable String action){return service.timerAction(workspaceId,id,action);}
    @DeleteMapping("/timers/{id}") public void deleteTimer(@PathVariable String workspaceId,@PathVariable String id){service.deleteTimer(workspaceId,id);}
    @GetMapping("/reminders") public Object reminders(@PathVariable String workspaceId){return service.reminders(workspaceId);}
    @PostMapping("/reminders") public Object createReminder(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.saveReminder(workspaceId,"",body);}
    @PutMapping("/reminders/{id}") public Object updateReminder(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){return service.saveReminder(workspaceId,id,body);}
    @DeleteMapping("/reminders/{id}") public void deleteReminder(@PathVariable String workspaceId,@PathVariable String id){service.deleteReminder(workspaceId,id);}
    @GetMapping("/notifications") public Object notifications(@PathVariable String workspaceId){return service.notifications(workspaceId);}
    @PostMapping("/notifications/{id}/acknowledge") public Object acknowledge(@PathVariable String workspaceId,@PathVariable String id){return service.acknowledge(workspaceId,id);}
    @GetMapping("/rules") public Object rules(@PathVariable String workspaceId){return service.rules(workspaceId);}
    @PostMapping("/rules") public Object createRule(@PathVariable String workspaceId,@RequestBody Map<String,Object> body){return service.saveRule(workspaceId,"",body);}
    @PutMapping("/rules/{id}") public Object updateRule(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){return service.saveRule(workspaceId,id,body);}
    @PostMapping("/rules/{id}/duplicate") public Object duplicateRule(@PathVariable String workspaceId,@PathVariable String id){return service.duplicateRule(workspaceId,id);}
    @PostMapping("/rules/{id}/enabled") public Object enabled(@PathVariable String workspaceId,@PathVariable String id,@RequestBody Map<String,Object> body){return service.enableRule(workspaceId,id,Boolean.TRUE.equals(body.get("enabled")));}
    @PostMapping("/rules/{id}/test") public Object test(@PathVariable String workspaceId,@PathVariable String id){return service.testRule(workspaceId,id);}
    @PostMapping("/rules/{id}/run") public Object run(@PathVariable String workspaceId,@PathVariable String id){return service.runRule(workspaceId,id);}
    @DeleteMapping("/rules/{id}") public void deleteRule(@PathVariable String workspaceId,@PathVariable String id){service.deleteRule(workspaceId,id);}
    @GetMapping("/executions") public Object executions(@PathVariable String workspaceId){return service.executions(workspaceId);}
}
