package com.example.takeout.model.catalog;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("set_meal_dish")
public class SetMealDish {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long setMealId;
    private Long dishId;
    private Integer quantity;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSetMealId() {
        return setMealId;
    }

    public void setSetMealId(Long setMealId) {
        this.setMealId = setMealId;
    }

    public Long getDishId() {
        return dishId;
    }

    public void setDishId(Long dishId) {
        this.dishId = dishId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
