-- 1. 启用向量扩展
CREATE EXTENSION IF NOT EXISTS vector;

-- 2. 清理旧表
DROP TABLE IF EXISTS ticket_flow_logs;
DROP TABLE IF EXISTS ticket_handlers;
DROP TABLE IF EXISTS tickets;

-- 3. 创建工单表
CREATE TABLE tickets (
    id BIGSERIAL PRIMARY KEY,

    -- SaaS 核心字段
    ticket_no VARCHAR(64),         -- 业务流水号
    tenant_code VARCHAR(32),       -- 租户隔离标识
    tenant_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,

    -- 基础信息
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    module VARCHAR(50),            -- Replaces category
    priority VARCHAR(20) DEFAULT 'MEDIUM',
    status VARCHAR(20) DEFAULT 'OPEN',

    -- 多模态输入
    attachments JSONB,

    -- AI 诊断输出
    ai_analysis_summary TEXT,
    ai_analysis TEXT,              -- 详细分析过程
    possible_root_cause TEXT,
    suggested_solution TEXT,
    confidence_score DECIMAL(5,2),

    -- 人工与反馈
    assignee_id BIGINT,              -- Replaces assigned_agent_id for consistency
    assignee_name VARCHAR(100),      -- Added assignee name for display
    assigned_agent_id BIGINT,        -- Keep for compatibility if needed, or remove? I removed it in Entity, so remove here. Wait, Entity had assignedAgentId too? Let's check Ticket.java fields. I added assigneeId and assigneeName.
    human_feedback VARCHAR(20),

    -- 审计与控制
    is_deleted BOOLEAN DEFAULT FALSE,
    is_bug BOOLEAN DEFAULT FALSE,  -- Added
    source VARCHAR(20) DEFAULT 'WEB', -- Added
    version INT DEFAULT 1,
    sla_due_at TIMESTAMP,

    -- 审计时间
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP,
    conversation_history TEXT
);

-- 4. 创建 Ticket Handlers 表
CREATE TABLE ticket_handlers (
  id BIGSERIAL PRIMARY KEY,
  module VARCHAR(50) NOT NULL UNIQUE,
  handler_user_id BIGINT NOT NULL,
  handler_name VARCHAR(100) NOT NULL
);

-- 5. 创建 Ticket Flow Logs 表
CREATE TABLE ticket_flow_logs (
  id BIGSERIAL PRIMARY KEY,
  ticket_id BIGINT NOT NULL,
  operator VARCHAR(50),
  action VARCHAR(50),
  from_state VARCHAR(50),
  to_state VARCHAR(50),
  remarks TEXT,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 6. 创建 Users Tables (Refactored for SaaS)
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS end_users;
DROP TABLE IF EXISTS employees;

-- End Users (Customers)
CREATE TABLE IF NOT EXISTS end_users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(100),
    tenant_id BIGINT DEFAULT 1,
    is_vip BOOLEAN DEFAULT FALSE,
    real_name VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Employees (Staff)
CREATE TABLE IF NOT EXISTS employees (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL, -- ADMIN, SUPPORT
    employee_id VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 7. 初始化数据 (Handlers)
-- Assuming the seeded employees get IDs 1 (support) and 2 (admin)
-- Let's map CUSTOMER module to 'support' (ID 1)
INSERT INTO ticket_handlers (module, handler_user_id, handler_name) VALUES 
('CUSTOMER', 1, 'Support Team'),
('ORDER', 1, 'Support Team');

-- 8. 初始化数据 (Users)
-- Password "password" -> $2a$10$PrI5Gk9L.tSZiW9FXhTS8O8Mz9E97k2FZbFvGffaSsiT0lB.eTKLy

INSERT INTO end_users (username, password_hash, email, real_name, tenant_id, is_vip)
VALUES ('alex', '$2a$10$oaIUzti33CXc78VkL3nOJe/cUfHGgwPFaWasXgADnSMTEpoXU.iK.', 'alex@example.com', 'Alex Customer', 1, TRUE);

INSERT INTO employees (username, password_hash, role, employee_id)
VALUES ('support', '$2a$10$oaIUzti33CXc78VkL3nOJe/cUfHGgwPFaWasXgADnSMTEpoXU.iK.', 'SUPPORT', 'EMP-001');

INSERT INTO employees (username, password_hash, role, employee_id)
VALUES ('admin', '$2a$10$oaIUzti33CXc78VkL3nOJe/cUfHGgwPFaWasXgADnSMTEpoXU.iK.', 'ADMIN', 'EMP-000');

-- CRM客户表 (用于AI诊断演示)
CREATE TABLE IF NOT EXISTS crm_customer (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(20),
    company VARCHAR(200),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE, FREEZED, PUBLIC_POOL
    level VARCHAR(20) DEFAULT '普通客户',            -- VIP, 普通客户, 高风险用户
    owner_id VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_customer_name ON crm_customer(name);
CREATE INDEX idx_customer_phone ON crm_customer(phone);
CREATE INDEX idx_customer_company ON crm_customer(company);

-- Mock 客户数据 (用于诊断演示)
INSERT INTO crm_customer (name, phone, company, status, level, owner_id) VALUES
('张三', '13800138001', '测试公司A', 'FREEZED', '高风险用户', NULL),
('李四', '13800138002', '测试公司B', 'PUBLIC_POOL', '普通客户', NULL),
('王五', '13800138003', '测试公司C', 'ACTIVE', 'VIP', 'sales_001');

-- 9. 创建索引
CREATE INDEX idx_tickets_tenant_user ON tickets(tenant_id, user_id);
CREATE INDEX idx_tickets_status ON tickets(status);
CREATE INDEX idx_ticket_flow_logs_ticket_id ON ticket_flow_logs(ticket_id);
CREATE INDEX idx_end_users_username ON end_users(username);
CREATE INDEX idx_employees_username ON employees(username);

-- 10. AI Vector Store
CREATE TABLE IF NOT EXISTS vector_store (
    id uuid DEFAULT gen_random_uuid() PRIMARY KEY,
    content text,
    metadata json,
    embedding vector(1536)
);
CREATE INDEX ON vector_store USING HNSW (embedding vector_cosine_ops);

-- 11. 登录令牌持久化 (解决后端重启强制登录问题)
CREATE TABLE IF NOT EXISTS user_tokens (
    token VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_user_tokens_user_id ON user_tokens(user_id);
