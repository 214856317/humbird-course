package com.humbird.single.user.dto;

/**
 * 骑手署名所需的最小用户信息（UserQueryApi 的返回契约）。
 * 只带接口真正需要的字段——契约越窄，跨服务调用传输的越少，边界越稳。
 */
public class UserBrief {

    private Long id;
    private String nickname;
    private String phone;

    public UserBrief() {
    }

    public UserBrief(Long id, String nickname, String phone) {
        this.id = id;
        this.nickname = nickname;
        this.phone = phone;
    }

    public static UserBrief from(com.humbird.single.user.entity.User user) {
        if (user == null) {
            return null;
        }
        return new UserBrief(user.getId(), user.getNickname(), user.getPhone());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
