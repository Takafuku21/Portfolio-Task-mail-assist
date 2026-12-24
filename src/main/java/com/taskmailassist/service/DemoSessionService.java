package com.taskmailassist.service;

import java.nio.file.*;
import java.time.*;
import java.util.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.taskmailassist.mapper.*;
import com.taskmailassist.model.*;

/** Per-visitor demo identity, workspace and server-enforced session lifecycle. */
@Service
@Profile("demo")
public class DemoSessionService {
    public static final String SESSION_KEY = "TASKMAIL_DEMO_SESSION";
    private final UserMapper users;
    private final WorkspaceMapper workspaces;
    private final TaskMapper tasks;
    private final PasswordEncoder passwords;
    private final tools.jackson.databind.json.JsonMapper json;
    private final Path storageRoot;
    private final Duration idle, maximum, warning;
    private final Phase5Service contacts;

    public DemoSessionService(UserMapper users, WorkspaceMapper workspaces, TaskMapper tasks,
            PasswordEncoder passwords, tools.jackson.databind.json.JsonMapper json,
            @Value("${taskmail.demo.storage-root}") String storageRoot,
            @Value("${taskmail.demo.idle-timeout:PT60M}") Duration idle,
            @Value("${taskmail.demo.max-duration:PT180M}") Duration maximum,
            @Value("${taskmail.demo.warning-before:PT5M}") Duration warning, Phase5Service contacts) {
        this.users=users; this.workspaces=workspaces; this.tasks=tasks; this.passwords=passwords;
        this.json=json; this.storageRoot=Path.of(storageRoot).toAbsolutePath().normalize();
        this.idle=idle; this.maximum=maximum; this.warning=warning;
        this.contacts=contacts;
        if (idle.isNegative() || idle.isZero() || maximum.compareTo(idle)<0 || warning.isNegative() || warning.compareTo(idle)>=0)
            throw new IllegalStateException("Invalid demo session durations");
    }

    @Transactional
    public Map<String,Object> start() {
        String userId=UUID.randomUUID().toString(), workspaceId=UUID.randomUUID().toString(), sessionId=UUID.randomUUID().toString();
        String login="demo-"+userId;
        users.insert(new AppUser(userId,login,passwords.encode(UUID.randomUUID().toString()),"DEMO",true,false));
        workspaces.insert(new WorkspaceRecord(workspaceId,"Demo Trade Operations","demo",LocalDate.now()),userId);
        LocalDateTime now=LocalDateTime.now();
        workspaces.createDemoSession(sessionId,userId,workspaceId,now);
        seed(workspaceId);
        return Map.of("sessionId",sessionId,"user",users.findById(userId),"workspaceId",workspaceId);
    }

    private void seed(String ws) {
        String[][] columns={
            {"orderNo","Order No.","text"}, {"product","Product","text"},
            {"customer","Customer","text"}, {"quantity","Ordered Qty","number"},
            {"remaining","Remaining Qty","number"}, {"dueDate","Requested Date","date"},
            {"confirmedDate","Confirmed Date","date"}, {"status","Status","select"},
            {"lineNo","Line No.","text"}, {"productCode","Product Code","text"},
            {"supplier","Supplier","text"}, {"shipped","Shipped Qty","number"},
            {"customerContact","顧客担当者","contact"}, {"supplierContact","仕入先担当者","contact"},
            {"warehouseContact","倉庫担当者","contact"}, {"forwarderContact","フォワーダー担当者","contact"},
            {"customsContact","通関担当者","contact"}, {"tradeContact","自社貿易部","contact"}
        };
        for (int i=0;i<columns.length;i++) {
            var c=columns[i];
            String options=c[0].equals("status")?"[\"Open\",\"Confirmed\",\"Overdue\",\"Ready to Ship\",\"Partially Shipped\",\"Completed\"]":"[]";
            workspaces.insertColumn(ws,new WorkspaceColumn(c[0],c[1],c[2],options,i<3,i,i<8));
        }
        LocalDate today=LocalDate.now();
        List<OrderLine> examples=List.of(
            new OrderLine("1042","VALVE-A","Industrial valves",240,0,1,4,5,null,"Open"),
            new OrderLine("1043","CTRL-B","Control modules",80,0,2,5,9,8,"Confirmed"),
            new OrderLine("1038","FIT-C","Steel fittings",1250,1250,1,3,-1,-2,"Completed"),
            new OrderLine("1044","SEAL-A","Valve seal kits",100,0,1,4,6,null,"Open"),
            new OrderLine("1045","GAUGE-D","Pressure gauges",60,0,2,3,-3,null,"Overdue"),
            new OrderLine("1046","PUMP-A","Transfer pumps",24,0,1,4,2,1,"Ready to Ship"),
            new OrderLine("1047","HOSE-C","Hydraulic hoses",150,90,1,3,4,3,"Partially Shipped"));
        for (OrderLine example:examples) {
            var values=new LinkedHashMap<String,Object>();
            int customer=example.customer(), supplier=example.supplier();
            String orderNo="PO-2026-"+example.order();
            values.put("orderNo",orderNo);
            values.put("lineNo","001");
            values.put("productCode",example.code());
            values.put("product",example.product());
            values.put("quantity",example.ordered());
            values.put("shipped",example.shipped());
            values.put("remaining",example.ordered()-example.shipped());
            values.put("dueDate",today.plusDays(example.requested()).toString());
            if(example.confirmed()!=null) values.put("confirmedDate",today.plusDays(example.confirmed()).toString());
            values.put("status",example.status());
            values.put("customer",customer==1?"デモ顧客A社":"デモ顧客B社");
            values.put("supplier",switch(supplier){case 3 -> "デモ国内仕入先"; case 4 -> "Demo Supplier A"; default -> "Demo Supplier B";});
            values.put("customerContact",DemoContactSamples.contactId(ws,customer));
            values.put("supplierContact",DemoContactSamples.contactId(ws,supplier));
            values.put("warehouseContact",DemoContactSamples.contactId(ws,7));
            values.put("forwarderContact",DemoContactSamples.contactId(ws,8));
            values.put("customsContact",DemoContactSamples.contactId(ws,9));
            values.put("tradeContact",DemoContactSamples.contactId(ws,11));
            TaskRecord t=new TaskRecord(); t.setId(orderNo);
            t.setValuesJson(json.writeValueAsString(values)); t.setSearchableText(String.join(" ",values.values().stream().map(String::valueOf).toList()));
            tasks.insert(ws,t);
        }
        contacts.initializeDemoWorkspace(ws);
    }

    private record OrderLine(String order,String code,String product,int ordered,int shipped,
            int customer,int supplier,int requested,Integer confirmed,String status) {}

    public boolean valid(String sessionId) {
        Map<String,Object> s=workspaces.activeDemoSession(sessionId); if(s==null)return false;
        LocalDateTime now=LocalDateTime.now();
        LocalDateTime started=time(s.get("startedAt")), last=time(s.get("lastActivityAt"));
        if(!now.isBefore(started.plus(maximum))&&!now.isEqual(started.plus(maximum))) { end(sessionId); return false; }
        if(!now.isBefore(last.plus(idle))&&!now.isEqual(last.plus(idle))) { end(sessionId); return false; }
        return true;
    }
    public Map<String,Object> status(String id) {
        if(!valid(id))return Map.of("active",false);
        Map<String,Object>s=workspaces.activeDemoSession(id); LocalDateTime now=LocalDateTime.now();
        LocalDateTime started=time(s.get("startedAt")),last=time(s.get("lastActivityAt"));
        long remaining=Math.max(0,Math.min(Duration.between(now,last.plus(idle)).toSeconds(),Duration.between(now,started.plus(maximum)).toSeconds()));
        return Map.of("active",true,"remainingSeconds",remaining,"warning",remaining<=warning.toSeconds(),"workspaceId",s.get("workspaceId"));
    }
    public void touch(String id) { if(valid(id))workspaces.touchDemoSession(id,LocalDateTime.now()); }
    @Transactional public void reset(String id) {
        Map<String,Object>s=workspaces.activeDemoSession(id);
        if(s==null||!valid(id))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED,"Demo session expired");
        String userId=String.valueOf(s.get("userId")),workspaceId=String.valueOf(s.get("workspaceId"));
        workspaces.deleteOwnedGeneratedDocuments(userId);
        workspaces.deleteOwnedWorkspaces(userId);
        deleteUserFiles(userId);
        workspaces.insert(new WorkspaceRecord(workspaceId,"Demo Trade Operations","demo",LocalDate.now()),userId);
        seed(workspaceId);
    }
    @Transactional public void end(String id) {
        Map<String,Object>s=workspaces.demoSession(id); if(s==null)return;
        String userId=String.valueOf(s.get("userId")), ws=String.valueOf(s.get("workspaceId"));
        if(s.get("endedAt")==null)workspaces.endDemoSession(id,LocalDateTime.now(),"pending cleanup");
        try {
            deleteUserFiles(userId);
            workspaces.deleteOwnedGeneratedDocuments(userId);
            workspaces.deleteOwnedWorkspaces(userId);
            users.deleteDemoUser(userId);
            workspaces.deleteDemoSession(id);
        } catch(Exception ex) {
            workspaces.endDemoSession(id,LocalDateTime.now(),ex.getClass().getSimpleName()+": "+Objects.toString(ex.getMessage(),"cleanup failed"));
        }
    }
    private void deleteUserFiles(String userId) {
        Path userDir=storageRoot.resolve(userId).normalize();
        if(userDir.startsWith(storageRoot) && Files.exists(userDir)) {
            try(var paths=Files.walk(userDir)) { for(Path path:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path); }
            catch(java.io.IOException ex) { throw new IllegalStateException("Could not remove demo files",ex); }
        }
    }
    @Scheduled(fixedDelayString="${taskmail.demo.cleanup-interval:PT15M}")
    public void cleanupExpired() {
        for(Map<String,Object>s:workspaces.activeDemoSessions()) {
            String id=String.valueOf(s.get("id")); LocalDateTime now=LocalDateTime.now();
            if(!now.isBefore(time(s.get("startedAt")).plus(maximum)) || !now.isBefore(time(s.get("lastActivityAt")).plus(idle))) end(id);
        }
        for(Map<String,Object>s:workspaces.demoSessionsNeedingCleanup()) end(String.valueOf(s.get("id")));
    }
    private LocalDateTime time(Object value) { return value instanceof java.sql.Timestamp t?t.toLocalDateTime(): (LocalDateTime)value; }
}
