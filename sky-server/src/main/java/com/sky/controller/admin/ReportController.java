package com.sky.controller.admin;

import com.sky.dto.DataOverViewQueryDTO;
import com.sky.result.Result;
import com.sky.service.ReportService;
import com.sky.vo.OrderReportVO;
import com.sky.vo.SalesTop10ReportVO;
import com.sky.vo.TurnoverReportVO;
import com.sky.vo.UserReportVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletResponse;

/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/10 上午11:19 */
@RestController
@RequestMapping("/admin/report")
@Slf4j
@Api(tags = "统计报表相关接口")
public class ReportController {

    @Autowired
    private ReportService service;


    @GetMapping("/turnoverStatistics")
    @ApiOperation("营业额统计")
    public Result<TurnoverReportVO> turnoverStatistics(DataOverViewQueryDTO dataOverViewQueryDTO){
        TurnoverReportVO result = service.turnoverStatistics(dataOverViewQueryDTO);
        return Result.success(result);
    }

    @GetMapping("/ordersStatistics")
    @ApiOperation("订单统计")
    public Result<OrderReportVO> ordersStatistics(DataOverViewQueryDTO dataOverViewQueryDTO){
        OrderReportVO result = service.ordersStatistics(dataOverViewQueryDTO);
        return Result.success(result);
    }

    @GetMapping("/userStatistics")
    @ApiOperation("用户统计")
    public Result<UserReportVO> userStatistics(DataOverViewQueryDTO dataOverViewQueryDTO){
        UserReportVO result = service.userStatistics(dataOverViewQueryDTO);
        return Result.success(result);
    }

    @GetMapping("/top10")
    @ApiOperation("销量排名")
    public Result<SalesTop10ReportVO> top10(DataOverViewQueryDTO dataOverViewQueryDTO){
        SalesTop10ReportVO result = service.top10(dataOverViewQueryDTO);
        return Result.success(result);
    }

    @GetMapping("/export")
    @ApiOperation("导出Excel报表")
    public Result export(HttpServletResponse response){
        service.export(response);
        return Result.success();
    }
}
