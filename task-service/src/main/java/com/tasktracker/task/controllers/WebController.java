package com.tasktracker.task.controllers;

import com.tasktracker.common.helper.HeaderHelper;
import com.tasktracker.task.application.TaskService;
import com.tasktracker.task.domain.enums.TaskStatus;
import com.tasktracker.task.infrastructure.web.dto.TaskResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequestMapping("/tasks")
@RequiredArgsConstructor
public class WebController {

    @Value("${jwt.cookie-name}")
    private String cookieName;

    private final HeaderHelper headerHelper;

    private final TaskService taskService;


    @GetMapping
    public String getAllTask(@RequestParam(required = false)TaskStatus status, HttpServletRequest request, Model model) {
        String jwt = headerHelper.extractJwt(request);

        List<TaskResponse> tasks = status != null
                ? taskService.getTasksByStatus(status)
                : taskService.getAllTasks();
        model.addAttribute("tasks", tasks);
        model.addAttribute("statuses", TaskStatus.values());
        model.addAttribute("selectedStatus", status);

        return "tasks/list";
    }


}
