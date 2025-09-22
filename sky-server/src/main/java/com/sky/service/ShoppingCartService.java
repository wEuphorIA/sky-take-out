package com.sky.service;

import com.sky.dto.OrderRepetition;
import com.sky.dto.ShoppingCartDTO;
import com.sky.entity.ShoppingCart;

import java.util.List;

public interface ShoppingCartService {
    void add(ShoppingCartDTO dto);

    List<ShoppingCart> list();

    void clean();

    void sub(ShoppingCartDTO dto);

    void add(OrderRepetition orderRepetition);
}
