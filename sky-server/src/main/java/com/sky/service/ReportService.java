package com.sky.service;

import com.sky.dto.DataOverViewQueryDTO;
import com.sky.vo.OrderReportVO;
import com.sky.vo.SalesTop10ReportVO;
import com.sky.vo.TurnoverReportVO;
import com.sky.vo.UserReportVO;

import javax.servlet.http.HttpServletResponse;

public interface ReportService {
    TurnoverReportVO turnoverStatistics(DataOverViewQueryDTO dataOverViewQueryDTO);

    OrderReportVO ordersStatistics(DataOverViewQueryDTO dataOverViewQueryDTO);

    UserReportVO userStatistics(DataOverViewQueryDTO dataOverViewQueryDTO);

    SalesTop10ReportVO top10(DataOverViewQueryDTO dataOverViewQueryDTO);

    void export(HttpServletResponse response);
}
