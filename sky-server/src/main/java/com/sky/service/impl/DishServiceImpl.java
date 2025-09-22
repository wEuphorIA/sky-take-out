package com.sky.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.constant.StatusConstant;
import com.sky.context.BaseContext;
import com.sky.dto.DishDTO;
import com.sky.dto.DishPageQueryDTO;
import com.sky.entity.Dish;
import com.sky.entity.DishFlavor;
import com.sky.exception.DeletionNotAllowedException;
import com.sky.mapper.DishFlavorMapper;
import com.sky.mapper.DishMapper;
import com.sky.mapper.SetmealDishMapper;
import com.sky.result.PageResult;
import com.sky.service.DishService;
import com.sky.utils.SearchConditionUtils;
import com.sky.vo.DishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import static com.sky.utils.SearchConditionUtils.isNewSearchCondition;

/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/4 上午11:21 */
@Service
@Slf4j
public class DishServiceImpl implements DishService {

    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private DishFlavorMapper dishFlavorMapper;

    @Autowired
    private SetmealDishMapper setmealDishMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate; // 注入 RedisTemplate


    private static final String key = "dish:last_query:";

    @Override
    @Transactional
    public void save(DishDTO dishDTO) {

        // 保存基本信息
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.insert(dish);
        log.info("{}", dish);

        // 菜品口味
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if (flavors != null && !flavors.isEmpty()) {
            for (DishFlavor flavor : flavors) {
                flavor.setDishId(dish.getId());
            }
            log.info("{}", flavors);
            dishFlavorMapper.insertBatch(flavors);
            log.info("111");
        }
        log.info("{}", flavors);

    }

    @Override
    public PageResult page(DishPageQueryDTO dto) {


        Long userId = BaseContext.getCurrentId();

        String redisKey = key + userId;

        DishPageQueryDTO lastQuery = (DishPageQueryDTO) redisTemplate.opsForValue().get(redisKey);

        boolean isNewSearch = isNewSearchCondition(dto, lastQuery);
        if (isNewSearch) {
            dto.setPage(1);
            redisTemplate.opsForValue().set(redisKey, dto, 3, TimeUnit.MINUTES);
        }
        // isNewSearchCondition(dto, lastQuery,
        //         DishPageQueryDTO::getCategoryId,
        //         DishPageQueryDTO::getName,
        //         DishPageQueryDTO::getStatus
        //         );

        PageHelper.startPage(dto.getPage(), dto.getPageSize());

        List<DishVO> list = dishMapper.page(dto);
        Page<DishVO> p = (Page<DishVO>) list;

        return new PageResult(p.getTotal(), p.getResult());
    }

    @Override
    @Transactional
    public void delete(List<Long> ids) {

        // 起售中的菜品不能删除
        for (Long id : ids) {
            DishVO dish = dishMapper.getById(id);
            if (dish.getStatus() == StatusConstant.ENABLE) {
                throw new DeletionNotAllowedException(MessageConstant.DISH_ON_SALE);
            }
        }
        // 判断这个是不是在一个套餐里面不然不能删
        List<Long> setmealId = setmealDishMapper.getSetmealIdsByDishIds(ids);
        if (setmealId != null && !setmealId.isEmpty()){
            throw new DeletionNotAllowedException(MessageConstant.DISH_BE_RELATED_BY_SETMEAL);
        }

        // 先删除基本信息
        dishMapper.deleteBatch(ids);

        // 在删除口味
        dishFlavorMapper.deleteBatch(ids);
    }

    @Override
    public DishVO getById(Long id) {
        return dishMapper.getById(id);
    }

    @Override
    @Transactional
    public void update(DishDTO dishDTO) {

        //先修改基本信息
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.update(dish);

        //在修改品味信息
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if (flavors != null && !flavors.isEmpty()) {

            List<Long> longs = new ArrayList<>();
            longs.add(dishDTO.getId());
            dishFlavorMapper.deleteBatch(longs);

            for (DishFlavor flavor : flavors) {
                flavor.setDishId(dish.getId());
            }
            dishFlavorMapper.insertBatch(flavors);
        }
    }

    @Override
    public List<Dish> list(Long categoryId) {
        return dishMapper.list(categoryId);
    }

    @Override
    public void startOrStop(Integer status, Long id) {
        Dish dish = Dish.builder().id(id).status(status).build();
        dishMapper.update(dish);
    }

    @Override
    public List<DishVO> listWithFlavor(Long categoryId) {
        //根据套餐id查询包含的菜品
        List<Dish> dishes = dishMapper.list(categoryId);

        List<DishVO> dishVOList = new ArrayList<>();

        for (Dish dish : dishes) {
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(dish,dishVO);
            //根据菜品id查询对应的口味
            List<DishFlavor> flavors = dishFlavorMapper.getByDishId(dish.getId());

            dishVO.setFlavors(flavors);
            dishVOList.add(dishVO);
        }
        return dishVOList;
    }

    /**
     * 判断是否为新搜索条件
     */
    private boolean isNewSearchCondition(DishPageQueryDTO current, DishPageQueryDTO last) {
        if (last == null) {
            return true; // 第一次搜索
        }
        return !Objects.equals(current.getName(), last.getName()) ||
                !Objects.equals(current.getCategoryId(), last.getCategoryId()) ||
                !Objects.equals(current.getStatus(), last.getStatus());
    }


}
