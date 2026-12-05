-- Token bucket rate limiter, executed atomically inside Redis.
-- KEYS[1] = bucket key
-- ARGV[1] = capacity (max tokens)   ARGV[2] = refill rate (tokens per second)
-- Returns { allowed (1/0), tokens left (floor), retry-after in ms (0 when allowed) }
local capacity = tonumber(ARGV[1])
local refill = tonumber(ARGV[2])

local t = redis.call('TIME')
local now = tonumber(t[1]) * 1000 + math.floor(tonumber(t[2]) / 1000)

local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(data[1])
local ts = tonumber(data[2])
if tokens == nil or ts == nil then
  tokens = capacity
  ts = now
end

local elapsed = math.max(0, now - ts)
tokens = math.min(capacity, tokens + elapsed * refill / 1000)

local allowed = 0
local retry = 0
if tokens >= 1 then
  tokens = tokens - 1
  allowed = 1
else
  retry = math.ceil((1 - tokens) / refill * 1000)
end

redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
redis.call('PEXPIRE', KEYS[1], math.ceil(capacity / refill * 1000) + 1000)

return { allowed, math.floor(tokens), retry }
