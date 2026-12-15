-- 固定窗口限流：key 为 rl:{维度}:{ID}:{秒级时间戳}
local current = redis.call('INCR', KEYS[1])
if current == 1 then
    redis.call('EXPIRE', KEYS[1], ARGV[1])
end
return current
