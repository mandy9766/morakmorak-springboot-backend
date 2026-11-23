INSERT INTO member (
    email,
    password,
    nickname,
    role,
    status
) VALUES (
    'admin@nanum.local',
    '$2a$10$sW/GJSczM.eBWa7eOj7mpe89I3H9N4QfA0gfgFPUVxQaxBo6c3N.O',
    'admin',
    'ADMIN',
    'ACTIVE'
)
ON DUPLICATE KEY UPDATE
    role = 'ADMIN',
    status = 'ACTIVE';
