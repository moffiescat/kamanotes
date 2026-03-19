package com.kama.notes.model.base;

import lombok.Data;

/**
 * 空响应类，用于表示无数据返回的情况
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)//用于排除null字段
public class EmptyVO {
    private boolean empty = true;
    private EmptyVO(){}
    public static final EmptyVO INSTANCE = new EmptyVO();
}
//单例模式，应该还有优化空间
//git仓库返回测试