package com.sky.service.impl;

import com.sky.context.BaseContext;
import com.sky.dto.OrderRepetition;
import com.sky.dto.ShoppingCartDTO;
import com.sky.entity.ShoppingCart;
import com.sky.mapper.DishMapper;
import com.sky.mapper.SetmealMapper;
import com.sky.mapper.ShoppingCartMapper;
import com.sky.service.ShoppingCartService;
import com.sky.vo.DishVO;
import com.sky.vo.SetmealVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/7 下午8:32 */
@Service
public class ShoppingCartServiceImpl implements ShoppingCartService {


    @Autowired
    private ShoppingCartMapper shoppingCartMapper;

    // Redis键前缀
    private static final String CART_KEY_PREFIX = "cart:user:";
    private static final long CART_EXPIRE_DAYS = 1; // 购物车数据保存1天

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private DishMapper dishMapper;

    @Autowired
    private SetmealMapper setmealMapper;

    @Override
    public void add(ShoppingCartDTO dto) {
        //
        // ShoppingCart shoppingCart = new ShoppingCart();
        //
        // BeanUtils.copyProperties(dto, shoppingCart);
        //
        // shoppingCart.setUserId(BaseContext.getCurrentId());
        //
        // //判断当前加入到购物车的商品是否存在了，如果存在就+1
        // List<ShoppingCart> list = ShoppingCartMapper.list(shoppingCart);
        // if (list != null && !list.isEmpty()) {
        //     ShoppingCart cart = list.get(0);
        //     cart.setNumber(cart.getNumber() + 1);
        //     ShoppingCartMapper.updateNumberById(cart);
        // } else {
        //     //如果不存在就新增一条数据
        //     //判断当前添加到购物车的是菜品还是套餐
        //     Long dishId = dto.getDishId();
        //     if (dishId != null) {
        //         DishVO dishVO = dishMapper.getById(dishId);
        //         shoppingCart.setName(dishVO.getName());
        //         shoppingCart.setImage(dishVO.getImage());
        //         shoppingCart.setAmount(dishVO.getPrice());
        //     }
        //     Long setmealId = dto.getSetmealId();
        //     if (setmealId != null) {
        //         SetmealVO setmealVO = setmealMapper.selectById(setmealId);
        //         shoppingCart.setName(setmealVO.getName());
        //         shoppingCart.setImage(setmealVO.getImage());
        //         shoppingCart.setAmount(setmealVO.getPrice());
        //     }
        //     shoppingCart.setNumber(1);
        //     shoppingCart.setCreateTime(LocalDateTime.now());
        //     ShoppingCartMapper.insert(shoppingCart);
        // }

        Long userId = BaseContext.getCurrentId();

        String cartKey = getCartKey(userId);

        String itemKey = buildCartItemKey(dto.getDishId(), dto.getSetmealId(), dto.getDishFlavor());

        ShoppingCart existingItem = (ShoppingCart) redisTemplate.opsForHash().get(cartKey, itemKey);

        if (existingItem != null) {
            // 已存在，数量+1
            existingItem.setNumber(existingItem.getNumber() + 1);
            System.out.println(existingItem);
            redisTemplate.opsForHash().put(cartKey, itemKey, existingItem);
        } else {
            // 不存在，创建新购物车项
            ShoppingCart newItem = createNewCartItem(dto, userId);
            redisTemplate.opsForHash().put(cartKey, itemKey, newItem);
        }

        // 设置过期时间
        redisTemplate.expire(cartKey, CART_EXPIRE_DAYS, TimeUnit.DAYS);

    }

    @Override
    public List<ShoppingCart> list() {
        Long userId = BaseContext.getCurrentId();
        String cartKey = getCartKey(userId);

        List<Object> values = redisTemplate.opsForHash().values(cartKey);
        return values.stream()
                .map(obj -> (ShoppingCart) obj)
                .collect(Collectors.toList());
        // return ShoppingCartMapper.list(ShoppingCart.builder().userId(BaseContext.getCurrentId()).build());
    }

    @Override
    public void clean() {

        // ShoppingCartMapper.delete(BaseContext.getCurrentId());

        Long userId = BaseContext.getCurrentId();
        String cartKey = getCartKey(userId);
        redisTemplate.delete(cartKey);
    }

    @Override
    public void sub(ShoppingCartDTO dto) {

        // ShoppingCart shoppingCart = new ShoppingCart();
        //
        // BeanUtils.copyProperties(dto, shoppingCart);
        //
        // shoppingCart.setUserId(BaseContext.getCurrentId());
        //
        // //判断当前加入到购物车的商品是否存在了，如果存在就-1
        // List<ShoppingCart> list = ShoppingCartMapper.list(shoppingCart);
        // if (list != null && !list.isEmpty()) {
        //     ShoppingCart cart = list.get(0);
        //     if (cart.getNumber() > 1) {
        //         cart.setNumber(cart.getNumber() - 1);
        //         ShoppingCartMapper.updateNumberById(cart);
        //     }else {
        //         ShoppingCartMapper.deleteById(cart.getId());
        //     }
        // }

        Long userId = BaseContext.getCurrentId();
        String cartKey = getCartKey(userId);
        String itemKey = buildCartItemKey(dto.getDishId(), dto.getSetmealId(), dto.getDishFlavor());

        // 从Redis获取购物车项
        ShoppingCart cartItem = (ShoppingCart) redisTemplate.opsForHash().get(cartKey, itemKey);

        if (cartItem == null) {
            throw new RuntimeException("购物车中不存在该商品");
        }

        if (cartItem.getNumber() > 1) {
            // 数量大于1，减1
            cartItem.setNumber(cartItem.getNumber() - 1);
            redisTemplate.opsForHash().put(cartKey, itemKey, cartItem);
        } else {
            // 数量等于1，删除该商品
            redisTemplate.opsForHash().delete(cartKey, itemKey);
        }
    }
    //再来一单
    @Override
    public void add(OrderRepetition orderRepetition) {
        // 创建新购物车项
        ShoppingCartDTO shoppingCartDTO = new ShoppingCartDTO();

        BeanUtils.copyProperties(orderRepetition,shoppingCartDTO);

        Long userId = BaseContext.getCurrentId();

        ShoppingCart newItem = createNewCartItem(shoppingCartDTO, userId,orderRepetition.getNumber(),orderRepetition.getAmount());

        String cartKey = getCartKey(userId);

        String itemKey = buildCartItemKey(orderRepetition.getDishId(), orderRepetition.getSetmealId(), orderRepetition.getDishFlavor());

        redisTemplate.opsForHash().put(cartKey, itemKey, newItem);
    }

    private ShoppingCart createNewCartItem(ShoppingCartDTO shoppingCartDTO, Long userId, Integer number, BigDecimal amount) {

        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO, shoppingCart);

        shoppingCart.setUserId(userId);
        shoppingCart.setNumber(number);
        shoppingCart.setAmount(amount);
        shoppingCart.setCreateTime(LocalDateTime.now());

        // 设置商品详细信息
        setItemInfo(shoppingCart, shoppingCartDTO.getDishId(), shoppingCartDTO.getSetmealId());

        return shoppingCart;
    }

    //构建key
    private String buildCartItemKey(Long dishId, Long setmealId, String dishFlavor) {
        if (dishId != null) {
            return "dish:" + dishId + (dishFlavor != null ? ":flavor:" + dishFlavor.hashCode() : "");
        } else if (setmealId != null) {
            return "setmeal:" + setmealId;
        }
        throw new RuntimeException("购物车项必须包含菜品或套餐");
    }

    /**
     * 获取购物车Redis键
     */
    private String getCartKey(Long userId) {
        return CART_KEY_PREFIX + userId;
    }

    /**
     * 设置商品详细信息
     */
    private void setItemInfo(ShoppingCart shoppingCart, Long dishId, Long setmealId) {
        if (dishId != null) {
            DishVO dishVO = dishMapper.getById(dishId);
            shoppingCart.setName(dishVO.getName());
            shoppingCart.setImage(dishVO.getImage());
            shoppingCart.setAmount(dishVO.getPrice());
        } else if (setmealId != null) {
            SetmealVO setmealVO = setmealMapper.selectById(setmealId);
            shoppingCart.setName(setmealVO.getName());
            shoppingCart.setImage(setmealVO.getImage());
            shoppingCart.setAmount(setmealVO.getPrice());
        }
    }

    /**
     * 创建新的购物车项
     */
    private ShoppingCart createNewCartItem(ShoppingCartDTO dto, Long userId) {
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(dto, shoppingCart);
        shoppingCart.setUserId(userId);
        shoppingCart.setNumber(1);
        shoppingCart.setCreateTime(LocalDateTime.now());

        // 设置商品详细信息
        setItemInfo(shoppingCart, dto.getDishId(), dto.getSetmealId());

        return shoppingCart;
    }
}
