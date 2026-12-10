-- Reference data: teams, IT services, SLA policies, classification rules.
-- Demo users and demo incidents are created at first start by DemoDataSeeder (BCrypt needs Java).

INSERT INTO teams (name, specialization, available, max_capacity) VALUES
  ('Database Administration', 'DATABASE',    TRUE, 8),
  ('Backend Engineering',     'API',         TRUE, 10),
  ('Network Operations',      'NETWORK',     TRUE, 8),
  ('Application Support',     'APPLICATION', TRUE, 12),
  ('Security Operations',     'SECURITY',    TRUE, 6);

INSERT INTO services (name, description, category, criticality, health_status, availability_pct, last_check_at, customer_facing, active) VALUES
  ('Payment Gateway API',       'Processes card and wallet payments during checkout',        'API',         'CRITICAL', 'HEALTHY', 99.98, now(), TRUE,  TRUE),
  ('Authentication Service',    'Login, single sign-on and token issuance',                  'API',         'CRITICAL', 'HEALTHY', 99.95, now(), TRUE,  TRUE),
  ('Customer Database',         'Primary PostgreSQL cluster holding customer records',       'DATABASE',    'CRITICAL', 'HEALTHY', 99.99, now(), FALSE, TRUE),
  ('Order Processing Service',  'Order intake, validation and fulfilment orchestration',     'APPLICATION', 'HIGH',     'HEALTHY', 99.90, now(), TRUE,  TRUE),
  ('Notification Service',      'Email, SMS and push notification delivery',                 'APPLICATION', 'MEDIUM',   'HEALTHY', 99.80, now(), TRUE,  TRUE),
  ('Internal Reporting System', 'Business intelligence and finance reporting for staff',     'APPLICATION', 'LOW',      'HEALTHY', 99.50, now(), FALSE, TRUE),
  ('Corporate VPN Gateway',     'Secure remote access for employees',                        'NETWORK',     'HIGH',     'HEALTHY', 99.90, now(), FALSE, TRUE),
  ('Web Application Firewall',  'Edge firewall and threat detection for public endpoints',   'SECURITY',    'HIGH',     'HEALTHY', 99.97, now(), TRUE,  TRUE);

-- Demonstration SLA targets (configurable by an administrator).
-- They are NOT universal industry standards; real targets come from your contracts.
INSERT INTO sla_policies (priority, response_minutes, resolution_minutes, active) VALUES
  ('P1',   5,   60,   TRUE),
  ('P2',  15,  240,   TRUE),
  ('P3',  60,  480,   TRUE),
  ('P4', 240, 1440,   TRUE);

-- Evaluated in rule_order; the first matching active rule decides the priority.
-- If no rule matches, the scoring model in PriorityClassificationEngine is used.
INSERT INTO classification_rules (name, min_severity, min_criticality, customer_impact_required, min_affected_services, resulting_priority, rule_order, active) VALUES
  ('Critical alert on a critical service',           'CRITICAL', 'CRITICAL', FALSE, 1, 'P1', 10, TRUE),
  ('Critical alert with customer impact',            'CRITICAL', NULL,       TRUE,  1, 'P1', 20, TRUE),
  ('Wide outage: 3+ services affected (high+)',      'HIGH',     NULL,       FALSE, 3, 'P1', 30, TRUE),
  ('High severity with customer impact',             'HIGH',     NULL,       TRUE,  1, 'P2', 40, TRUE);
