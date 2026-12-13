package com.example.binaryworld.controller;

import com.example.binaryworld.entity.DailyVisitor;
import com.example.binaryworld.entity.TotalVisitor;
import com.example.binaryworld.service.VisitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 공용 복사본: binaryworld·game·vote·food·quiz·face 6곳 같이 고침 (같은 Guestbook·방문자 테이블을 씀)
@RestController
@RequestMapping("/api/visit")
@RequiredArgsConstructor
public class VisitorController {

    private final VisitorService visitorService;

    @GetMapping("/today")
    public List<DailyVisitor> getTodayVisitors() {
        return visitorService.getTodayAllVisitors();
    }

    @GetMapping("/total")
    public List<TotalVisitor> getTotalVisitors() {
        return visitorService.getAllTotalVisitors();
    }
}