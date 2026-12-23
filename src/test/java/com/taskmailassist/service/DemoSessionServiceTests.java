package com.taskmailassist.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.taskmailassist.mapper.*;
import com.taskmailassist.model.*;
import tools.jackson.databind.json.JsonMapper;

class DemoSessionServiceTests {
    @Test void resetRestoresOnlyTheCurrentGuestWorkspaceWithoutStartingANewSession() {
        WorkspaceMapper workspaces=mock(WorkspaceMapper.class);
        Map<String,Object> row=new HashMap<>();row.put("id","sid-reset");row.put("userId","uid-reset");row.put("workspaceId","wid-reset");row.put("startedAt",Timestamp.valueOf(LocalDateTime.now().minusMinutes(10)));row.put("lastActivityAt",Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)));row.put("endedAt",null);
        when(workspaces.activeDemoSession("sid-reset")).thenReturn(row);
        DemoSessionService service=new DemoSessionService(mock(UserMapper.class),workspaces,mock(TaskMapper.class),mock(PasswordEncoder.class),JsonMapper.builder().build(),"./data/demo/files",Duration.ofMinutes(60),Duration.ofMinutes(180),Duration.ofMinutes(5),mock(Phase5Service.class));
        service.reset("sid-reset");
        verify(workspaces).deleteOwnedWorkspaces("uid-reset");
        verify(workspaces).insert(new WorkspaceRecord("wid-reset","Demo Trade Operations","demo",LocalDate.now()),"uid-reset");
        verify(workspaces,times(12)).insertColumn(eq("wid-reset"),any(WorkspaceColumn.class));
        verify(workspaces,never()).endDemoSession(anyString(),any(),anyString());
        verify(workspaces,never()).deleteDemoSession(anyString());
    }

    @Test void createsSeparateGuestIdentitiesAndWorkspaces() {
        UserMapper users=mock(UserMapper.class); WorkspaceMapper workspaces=mock(WorkspaceMapper.class);
        DemoSessionService service=new DemoSessionService(users,workspaces,mock(TaskMapper.class),mock(PasswordEncoder.class),JsonMapper.builder().build(),"./data/demo/files",Duration.ofMinutes(60),Duration.ofMinutes(180),Duration.ofMinutes(5),mock(Phase5Service.class));
        when(users.findById(anyString())).thenAnswer(call -> new AppUser(call.getArgument(0),"demo", "hash", "DEMO",true,false));
        Map<String,Object> first=service.start(), second=service.start();
        assertNotEquals(first.get("sessionId"),second.get("sessionId"));
        assertNotEquals(first.get("workspaceId"),second.get("workspaceId"));
        assertEquals("DEMO",((AppUser)first.get("user")).role());
        verify(workspaces,times(2)).createDemoSession(anyString(),anyString(),anyString(),any(LocalDateTime.class));
        verify(workspaces,times(24)).insertColumn(anyString(),any(WorkspaceColumn.class));
        verify(users,times(2)).insert(any(AppUser.class));
    }

    @Test void rejectsExpiredSessionAndEndsItOnServer() {
        WorkspaceMapper workspaces=mock(WorkspaceMapper.class);
        Map<String,Object> row=new HashMap<>(); row.put("id","sid");row.put("userId","uid");row.put("workspaceId","wid");row.put("startedAt",Timestamp.valueOf(LocalDateTime.now().minusMinutes(61)));row.put("lastActivityAt",Timestamp.valueOf(LocalDateTime.now().minusMinutes(61)));row.put("endedAt",null);
        when(workspaces.activeDemoSession("sid")).thenReturn(row); when(workspaces.demoSession("sid")).thenReturn(row);
        DemoSessionService service=new DemoSessionService(mock(UserMapper.class),workspaces,mock(TaskMapper.class),mock(PasswordEncoder.class),JsonMapper.builder().build(),"./data/demo/files",Duration.ofMinutes(60),Duration.ofMinutes(180),Duration.ofMinutes(5),mock(Phase5Service.class));
        assertFalse(service.valid("sid"));
        verify(workspaces).endDemoSession(eq("sid"),any(LocalDateTime.class),eq("pending cleanup"));
        verify(workspaces).deleteOwnedWorkspaces("uid");
        verify(workspaces).deleteDemoSession("sid");
    }

    @Test void maximumDurationExpiresEvenWhenRecentlyActive() {
        WorkspaceMapper workspaces=mock(WorkspaceMapper.class);
        Map<String,Object> row=new HashMap<>(); row.put("id","sid-max");row.put("userId","uid-max");row.put("workspaceId","wid-max");row.put("startedAt",Timestamp.valueOf(LocalDateTime.now().minusMinutes(181)));row.put("lastActivityAt",Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)));row.put("endedAt",null);
        when(workspaces.activeDemoSession("sid-max")).thenReturn(row); when(workspaces.demoSession("sid-max")).thenReturn(row);
        DemoSessionService service=new DemoSessionService(mock(UserMapper.class),workspaces,mock(TaskMapper.class),mock(PasswordEncoder.class),JsonMapper.builder().build(),"./data/demo/files",Duration.ofMinutes(60),Duration.ofMinutes(180),Duration.ofMinutes(5),mock(Phase5Service.class));
        assertFalse(service.valid("sid-max"));
        verify(workspaces).deleteOwnedWorkspaces("uid-max");
    }
}
