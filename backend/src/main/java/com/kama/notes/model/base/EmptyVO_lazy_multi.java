package com.kama.notes.model.base;

import lombok.Data;

/**
 * 空响应类，用于表示无数据返回的情况
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EmptyVO{
    private boolean empty = true;
    private static volatile EmptyVO instance;
    private EmptyVO(){}

    public static EmptyVO getInstance(){
        if (instance == null) {
            synchronized(EmptyVO.class){
                if(instance == null){
                    instance = new EmptyVO();
                }
            }
        }
        return instance;
    }
}