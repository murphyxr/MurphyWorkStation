CREATE TABLE IF NOT EXISTS sys_user (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username   VARCHAR(50)  NOT NULL COMMENT '用户名',
  password   VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
  nickname   VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
  email      VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  role       VARCHAR(20)  DEFAULT 'USER' COMMENT '角色',
  status     INT          NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
  created_at DATETIME     NOT NULL COMMENT '创建时间',
  updated_at DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

CREATE TABLE IF NOT EXISTS sys_invite_code (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  code       VARCHAR(64)  NOT NULL COMMENT '邀请码',
  max_uses   INT          NOT NULL DEFAULT 1 COMMENT '可使用次数上限',
  used_count INT          NOT NULL DEFAULT 0 COMMENT '已使用次数',
  expire_at  DATETIME     DEFAULT NULL COMMENT '过期时间，NULL 表示长期有效',
  status     INT          NOT NULL DEFAULT 1 COMMENT '1可用 0禁用',
  remark     VARCHAR(255) DEFAULT NULL COMMENT '备注',
  created_at DATETIME     NOT NULL COMMENT '创建时间',
  updated_at DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_status_expire (status, expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='注册邀请码表';
