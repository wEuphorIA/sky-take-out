package com.sky.controller.admin;

import com.sky.constant.MessageConstant;
import com.sky.result.Result;
import com.sky.utils.AliyunOSSOperator;
import io.swagger.annotations.Api;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/4 上午11:07 */
@RestController
@RequestMapping("/admin/common")
@Api(tags = "通用接口相关接口")
@Slf4j
public class CommonController {

    @Autowired
    private AliyunOSSOperator aliyunOSSOperator;



    @PostMapping("/upload")
    public Result<String> upload(MultipartFile file){
        try {
            String url = aliyunOSSOperator.upload(file.getBytes(), file.getOriginalFilename());
            log.info("{}",url);
            return Result.success(url);
        } catch (Exception e) {
            return Result.error(MessageConstant.UPLOAD_FAILED);
        }

    }
}
