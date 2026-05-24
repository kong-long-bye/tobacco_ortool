package com.example.tobacco.common;

/**
 * 统一接口返回对象。
 *
 * @param <T> 返回数据类型
 */
public class ApiResult<T> {

    /** 状态码：200 表示成功，500 表示失败。 */
    public Integer code;

    /** 返回消息。 */
    public String message;

    /** 返回数据。 */
    public T data;

    /**
     * 创建成功返回结果。
     *
     * @param data 返回数据
     * @param <T> 返回数据类型
     * @return 成功结果
     */
    public static <T> ApiResult<T> success(T data) {
        ApiResult<T> result = new ApiResult<>();
        result.code = 200;
        result.message = "操作成功";
        result.data = data;
        return result;
    }

    /**
     * 创建无数据的成功返回结果。
     *
     * @return 成功结果
     */
    public static ApiResult<Void> success() {
        return success(null);
    }

    /**
     * 创建失败返回结果。
     *
     * @param message 失败消息
     * @return 失败结果
     */
    public static ApiResult<Void> fail(String message) {
        ApiResult<Void> result = new ApiResult<>();
        result.code = 500;
        result.message = message;
        result.data = null;
        return result;
    }
}
