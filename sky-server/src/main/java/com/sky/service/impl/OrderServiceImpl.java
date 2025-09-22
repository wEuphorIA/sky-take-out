package com.sky.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.context.BaseContext;
import com.sky.dto.*;
import com.sky.entity.*;
import com.sky.exception.AddressBookBusinessException;
import com.sky.exception.OrderBusinessException;
import com.sky.exception.ShoppingCartBusinessException;
import com.sky.mapper.AddressBookMapper;
import com.sky.mapper.OrderDetailMapper;
import com.sky.mapper.OrderMapper;
import com.sky.mapper.UserMapper;
import com.sky.result.PageResult;
import com.sky.service.OrderService;
import com.sky.service.ShoppingCartService;
import com.sky.utils.HttpClientUtil;
import com.sky.utils.WeChatPayUtil;
import com.sky.vo.OrderPaymentVO;
import com.sky.vo.OrderStatisticsVO;
import com.sky.vo.OrderSubmitVO;
import com.sky.vo.OrderVO;
import com.sky.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/8 上午9:16 */
@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    // @Value("${sky.shop.address}")
    // private String shopAddress;
    //
    // @Value("${sky.baidu.ak}")
    // private String ak;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private OrderDetailMapper orderDetailMapper;

    @Autowired
    private ShoppingCartService shoppingCartService;

    @Autowired
    private AddressBookMapper addressBookMapper;

    @Autowired
    private WebSocketServer webSocketServer;

    @Override
    @Transactional
    public OrderSubmitVO submitOrder(OrdersSubmitDTO dto) {

        // 处理业务异常
        // 地址簿为空，购物车数据为空
        AddressBook addressBook = addressBookMapper.getById(dto.getAddressBookId());
        if (addressBook == null) {
            throw new AddressBookBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
        }
        //查询当前用户的购物车信息
        List<ShoppingCart> list = shoppingCartService.list();
        if (list == null || list.isEmpty()) {
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }

        // checkOutOfRange(addressBook.getCityName() + addressBook.getDistrictName() + addressBook.getDetail());

        // 向订单表插入一条数据
        Orders orders = new Orders();

        BeanUtils.copyProperties(dto, orders);

        orders.setOrderTime(LocalDateTime.now());
        orders.setPayStatus(Orders.UN_PAID);
        orders.setStatus(Orders.PENDING_PAYMENT);
        orders.setNumber(String.valueOf(System.currentTimeMillis()));
        orders.setPhone(addressBook.getPhone());
        orders.setConsignee(addressBook.getConsignee());
        orders.setUserId(BaseContext.getCurrentId());

        //少了个字段详细地址
        orders.setAddress(addressBook.getDetail());
        orderMapper.insert(orders);

        // 向订单明细表插入多条数据
        List<OrderDetail> orderDetails = new ArrayList<>();
        for (ShoppingCart shoppingCart : list) {
            OrderDetail orderDetail = new OrderDetail();
            System.out.println(orderDetail);
            BeanUtils.copyProperties(shoppingCart, orderDetail);
            orderDetail.setOrderId(orders.getId()); //设置订单id
            orderDetails.add(orderDetail);
        }

        log.info("{}", orderDetails);
        orderDetailMapper.insert(orderDetails);

        // 清空当前用户的购物车
        shoppingCartService.clean();

        // 封装返回结果

        return OrderSubmitVO.builder()
                .id(orders.getId()).orderTime(orders.getOrderTime())
                .orderNumber(orders.getNumber()).orderAmount(orders.getAmount()).build();
    }

    /**
     订单支付

     @param ordersPaymentDTO
     @return
     */
    public OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception {
        // // 当前登录用户id
        // Long userId = BaseContext.getCurrentId();
        // User user = userMapper.getById(userId);
        //
        // //调用微信支付接口，生成预支付交易单
        // JSONObject jsonObject = weChatPayUtil.pay(
        //         ordersPaymentDTO.getOrderNumber(), //商户订单号
        //         new BigDecimal(0.01), //支付金额，单位 元
        //         "苍穹外卖订单", //商品描述
        //         user.getOpenid() //微信用户的openid
        // );
        //
        // if (jsonObject.getString("code") != null && jsonObject.getString("code").equals("ORDERPAID")) {
        //     throw new OrderBusinessException("该订单已支付");
        // }
        //
        // OrderPaymentVO vo = jsonObject.toJavaObject(OrderPaymentVO.class);
        // vo.setPackageStr(jsonObject.getString("package"));
        log.info("跳过微信支付，支付成功");
        paySuccess(ordersPaymentDTO.getOrderNumber());
        return new OrderPaymentVO();
    }

    /**
     支付成功，修改订单状态

     @param outTradeNo
     */
    public void paySuccess(String outTradeNo) {

        // 当前登录用户id
        Long userId = BaseContext.getCurrentId();

        // 根据订单号查询当前用户的订单
        Orders ordersDB = orderMapper.getByNumberAndUserId(outTradeNo, userId);

        // 根据订单id更新订单的状态、支付方式、支付状态、结账时间
        Orders orders = Orders.builder()
                .id(ordersDB.getId())
                .status(Orders.TO_BE_CONFIRMED)
                .payStatus(Orders.PAID)
                .checkoutTime(LocalDateTime.now())
                .build();

        //通过Websocket推送消息 type orderId content

        orderMapper.update(orders);

        Map map = new HashMap();
        map.put("type", 1);
        map.put("orderId", ordersDB.getId());
        map.put("content", "订单号" + outTradeNo);

        String json = JSONObject.toJSONString(map);
        log.info("{}", json);
        webSocketServer.sendToAllClient(json);
    }

    @Override
    public PageResult getHistoryOrders(OrdersPageQueryDTO dto) {

        PageHelper.startPage(dto.getPage(), dto.getPageSize());

        dto.setUserId(BaseContext.getCurrentId());

        Page<Orders> ordersList = orderMapper.getHistoryOrders(dto);

        List<OrderVO> list = new ArrayList<>();
        if (ordersList != null && !ordersList.isEmpty()) {
            for (Orders orders : ordersList) {
                Long id = orders.getId();
                List<OrderDetail> orderDetails = orderDetailMapper.getOrderById(id);
                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                orderVO.setOrderDetailList(orderDetails);
                list.add(orderVO);
            }
        }

        return new PageResult(ordersList.getTotal(), list);
    }

    @Override
    public OrderVO getOrderDetail(Long id) {

        Orders order = orderMapper.getOrderById(id);

        List<OrderDetail> orderDetails = orderDetailMapper.getOrderById(id);

        OrderVO orderVO = new OrderVO();
        BeanUtils.copyProperties(order, orderVO);

        orderVO.setOrderDetailList(orderDetails);

        return orderVO;
    }

    @Override
    public void cancelOrder(Long id) {
        Orders order = orderMapper.getOrderById(id);

        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        if (order.getStatus() > 2) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(order.getId());


        //如果用户在待接单状态下退款 需要退钱
        if (Orders.TO_BE_CONFIRMED.equals(order.getStatus())) {
            //调用微信支付退款接口
            //  weChatPayUtil.refund(
            //          ordersDB.getNumber(), //商户订单号
            //          ordersDB.getNumber(), //商户退款单号
            //          new BigDecimal(0.01),//退款金额，单位 元
            //          new BigDecimal(0.01));//原订单金额

            //支付状态修改为 退款
            orders.setPayStatus(Orders.REFUND);
        }
        //修改订单状态为已取消
        orders.setStatus(Orders.CANCELLED);
        orders.setCancelReason("用户取消");
        orders.setCancelTime(LocalDateTime.now());

        orderMapper.update(orders);
    }

    @Override
    public void repetition(Long id) {

        List<OrderDetail> orderDetails = orderDetailMapper.getOrderById(id);

        if (orderDetails != null && !orderDetails.isEmpty()) {
            for (OrderDetail orderDetail : orderDetails) {
                OrderRepetition orderRepetition = new OrderRepetition();

                BeanUtils.copyProperties(orderDetail, orderRepetition);
                log.info("再来一单：{}", orderRepetition);
                shoppingCartService.add(orderRepetition);
            }
        }

    }

    @Override
    public void reminder(Long id) {
        Orders order = orderMapper.getOrderById(id);

        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        Map map = new HashMap();
        map.put("type",2);
        map.put("orderId",id);
        map.put("content","订单号:" + order.getNumber());
        webSocketServer.sendToAllClient(JSON.toJSONString(map));
    }

    //订单搜索
    @Override
    public PageResult conditionSearch(OrdersPageQueryDTO dto) {

        PageHelper.startPage(dto.getPage(), dto.getPageSize());
        Page<OrderVO> p = orderMapper.list(dto);

        if (p != null && !p.isEmpty()) {
            for (OrderVO orderVO : p) {
                List<OrderDetail> orderDetails = orderDetailMapper.getOrderById(orderVO.getId());
                String orderDishes = getOrderDishesStr(orderDetails);
                orderVO.setOrderDishes(orderDishes);
            }
        }
        return new PageResult(p.getTotal(), p.getResult());
    }

    @Override
    public OrderStatisticsVO statistics() {

        Integer confirmed = orderMapper.countStatus(Orders.CONFIRMED);

        Integer deliveryInProgress = orderMapper.countStatus(Orders.DELIVERY_IN_PROGRESS);

        Integer toBeConfirmed = orderMapper.countStatus(Orders.TO_BE_CONFIRMED);

        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();

        orderStatisticsVO.setConfirmed(confirmed);

        orderStatisticsVO.setDeliveryInProgress(deliveryInProgress);

        orderStatisticsVO.setToBeConfirmed(toBeConfirmed);

        return orderStatisticsVO;
    }

    @Override
    public void confirm(OrdersConfirmDTO ordersConfirmDTO) {
        Orders orders = Orders.builder().id(ordersConfirmDTO.getId()).status(Orders.CONFIRMED).build();
        orderMapper.update(orders);
    }

    @Override
    public void reject(OrdersRejectionDTO ordersRejectionDTO) {

        Orders order = orderMapper.getOrderById(ordersRejectionDTO.getId());

        if (order == null || !Orders.TO_BE_CONFIRMED.equals(order.getStatus())) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        /*
        //支付状态
        Integer payStatus = ordersDB.getPayStatus();
        if (payStatus == Orders.PAID) {
            //用户已支付，需要退款
            String refund = weChatPayUtil.refund(
                    ordersDB.getNumber(),
                    ordersDB.getNumber(),
                    new BigDecimal(0.01),
                    new BigDecimal(0.01));
            log.info("申请退款：{}", refund);
        }
        */
        Orders orders = new Orders();

        orders.setId(order.getId());
        orders.setStatus(Orders.CANCELLED);
        orders.setPayStatus(Orders.REFUND);
        orders.setCancelTime(LocalDateTime.now());
        orders.setCancelReason("商家拒单");
        orders.setRejectionReason(ordersRejectionDTO.getRejectionReason());

        orderMapper.update(orders);
    }

    @Override
    public void cancel(OrdersCancelDTO ordersCancelDTO) {

        Orders order = orderMapper.getOrderById(ordersCancelDTO.getId());

        if (order == null) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        /*
        //支付状态
        Integer payStatus = ordersDB.getPayStatus();
        if (payStatus == Orders.PAID) {
            //用户已支付，需要退款
            String refund = weChatPayUtil.refund(
                    ordersDB.getNumber(),
                    ordersDB.getNumber(),
                    new BigDecimal(0.01),
                    new BigDecimal(0.01));
            log.info("申请退款：{}", refund);
        }
        */

        Orders orders = new Orders();
        orders.setId(ordersCancelDTO.getId());
        orders.setStatus(Orders.CANCELLED);
        orders.setCancelReason(ordersCancelDTO.getCancelReason());
        orders.setCancelTime(LocalDateTime.now());
        orders.setPayStatus(Orders.REFUND);
        orderMapper.update(orders);
    }

    @Override
    public void delivery(Long id) {

        Orders order = orderMapper.getOrderById(id);

        if (order == null) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        if (!Orders.CONFIRMED.equals(order.getStatus())) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(id);
        orders.setStatus(Orders.DELIVERY_IN_PROGRESS);

        orderMapper.update(orders);
    }

    @Override
    public void complete(Long id) {
        Orders order = orderMapper.getOrderById(id);

        if (order == null) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        if (!Orders.DELIVERY_IN_PROGRESS.equals(order.getStatus())) {
            throw new ShoppingCartBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(id);
        orders.setStatus(Orders.COMPLETED);

        orderMapper.update(orders);

    }


    private String getOrderDishesStr(List<OrderDetail> orderDetails) {
        List<String> list = orderDetails.stream().map(s ->
                s.getName() + "*" + s.getNumber() + ";"
        ).collect(Collectors.toList());

        return String.join("", list);
    }


    /**
     * 检查客户的收货地址是否超出配送范围
     * @param address
     */
    // private void checkOutOfRange(String address) {
    //     Map map = new HashMap();
    //     map.put("address",shopAddress);
    //     map.put("output","json");
    //     map.put("ak",ak);
    //
    //     //获取店铺的经纬度坐标
    //     String shopCoordinate = HttpClientUtil.doGet("https://api.map.baidu.com/geocoding/v3", map);
    //
    //     JSONObject jsonObject = JSON.parseObject(shopCoordinate);
    //     if(!jsonObject.getString("status").equals("0")){
    //         throw new OrderBusinessException("店铺地址解析失败");
    //     }
    //
    //     //数据解析
    //     JSONObject location = jsonObject.getJSONObject("result").getJSONObject("location");
    //     String lat = location.getString("lat");
    //     String lng = location.getString("lng");
    //     //店铺经纬度坐标
    //     String shopLngLat = lat + "," + lng;
    //
    //     map.put("address",address);
    //     //获取用户收货地址的经纬度坐标
    //     String userCoordinate = HttpClientUtil.doGet("https://api.map.baidu.com/geocoding/v3", map);
    //
    //     jsonObject = JSON.parseObject(userCoordinate);
    //     if(!jsonObject.getString("status").equals("0")){
    //         throw new OrderBusinessException("收货地址解析失败");
    //     }
    //
    //     //数据解析
    //     location = jsonObject.getJSONObject("result").getJSONObject("location");
    //     lat = location.getString("lat");
    //     lng = location.getString("lng");
    //     //用户收货地址经纬度坐标
    //     String userLngLat = lat + "," + lng;
    //
    //     map.put("origin",shopLngLat);
    //     map.put("destination",userLngLat);
    //     map.put("steps_info","0");
    //
    //     //路线规划
    //     String json = HttpClientUtil.doGet("https://api.map.baidu.com/directionlite/v1/driving", map);
    //
    //     jsonObject = JSON.parseObject(json);
    //     if(!jsonObject.getString("status").equals("0")){
    //         throw new OrderBusinessException("配送路线规划失败");
    //     }
    //
    //     //数据解析
    //     JSONObject result = jsonObject.getJSONObject("result");
    //     JSONArray jsonArray = (JSONArray) result.get("routes");
    //     Integer distance = (Integer) ((JSONObject) jsonArray.get(0)).get("distance");
    //
    //     if(distance > 5000){
    //         //配送距离超过5000米
    //         throw new OrderBusinessException("超出配送范围");
    //     }
}



