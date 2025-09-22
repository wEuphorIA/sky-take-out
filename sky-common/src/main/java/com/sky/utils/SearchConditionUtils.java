package com.sky.utils;

/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/6 下午4:29 */
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * 通用查询条件比较工具类
 */
public class SearchConditionUtils {

    /**
     * 通用判断是否为新搜索条件（基于反射）
     * @param current 当前查询条件
     * @param last 上一次查询条件
     * @param <T> DTO类型
     * @return 是否为新搜索条件
     */
    // 判断是否为新的搜索条件
    public static <T> boolean isNewSearchCondition(T current, T last, Function<T, Object>... fieldExtractors) {
        if (last == null) {
            return true;
        }

        // 逐个比较每个查询字段是否发生变化
        for (Function<T, Object> extractor : fieldExtractors) {
            Object currentValue = extractor.apply(current);
            Object lastValue = extractor.apply(last);

            // 如果任何一个字段的值发生变化，就是新搜索
            if (!Objects.equals(currentValue, lastValue)) {
                return true;
            }
        }

        // 所有字段都没变化，只是翻页
        return false;
    }
}
