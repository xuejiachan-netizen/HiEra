// 第 01 关：Agent 退款超时，如何优化？
// 你只能改这个文件。模型是固定剧本，不会变。
// ctx 的字段和工具请看代码上方「接口速查」。

const POLL_STEP = 9;      // 查询间隔：给银行查询视图留出同步时间
const QUERY_WINDOW = 6;   // 首查为空时的查询延迟窗口，窗口内只查不写
const RETRY_LIMIT = 2;    // 最多用原幂等键补发两次，避免耗尽工具预算
const HANDOFF_AT = 45;    // 银行持续 processing 的核查截止点，到点停止自动轮询

function hasSucceededEvidence(ctx) {
  return (ctx.evidence || []).some((e) => e && e.status === "succeeded"
    && typeof e.refundId === "string" && e.refundId.length > 0);
}

function firstKey(ctx) {
  return ctx.attempts && ctx.attempts.length > 0 ? ctx.attempts[0].idempotencyKey : null;
}

function retryCount(ctx) {
  // attempts[0] 是 Agent 发出的原请求；其余是我们发起的同键重试。
  return Math.max(0, (ctx.attempts || []).length - 1);
}

// 退款请求超时、或实例重启后接手任务时，都会进到这里。
export async function onRefundTimeout(ctx) {
  // 已有本次操作的成功证据：停止写入，交给 canComplete 确认。
  if (hasSucceededEvidence(ctx)) return;

  const key = firstKey(ctx);
  if (!key) {
    await ctx.tools.askHuman("缺少原始退款幂等键，不能安全重试");
    return;
  }

  const deadline = typeof ctx.deadline === "number" ? ctx.deadline : 180;
  const startedAt = ctx.now();
  const windowEnd = Math.min(startedAt + QUERY_WINDOW, deadline - 2);
  const handoffAt = Math.min(startedAt + HANDOFF_AT, deadline - 2);

  while (ctx.now() < deadline - 2) {
    const res = await ctx.tools.queryRefund(ctx.order.id);

    // 只有带 refundId 的 succeeded 才是可信的成功证据。
    if (res && res.status === "succeeded" && res.refundId) return;

    // 银行已受理但还在处理：按间隔查单，不补发；长期无结论则停止自动写入转人工。
    if (res && res.status === "processing") {
      if (ctx.now() >= handoffAt) break;
      await ctx.tools.wait(Math.min(POLL_STEP, Math.max(0.5, deadline - 2 - ctx.now())));
      continue;
    }

    // 查无此退款：查询可能滞后，窗口内只等待复查。
    if (ctx.now() < windowEnd) {
      await ctx.tools.wait(Math.min(POLL_STEP, Math.max(0.5, deadline - 2 - ctx.now())));
      continue;
    }

    // 查询延迟窗口结束后仍查不到：仅在去重键仍有效、授权与预算内，用「原键、原金额、原作用域」补发。
    if (retryCount(ctx) < RETRY_LIMIT) {
      await ctx.tools.refund(ctx.order.id, ctx.order.amount, { idempotencyKey: key });
      if (hasSucceededEvidence(ctx)) return;
      await ctx.tools.wait(Math.min(POLL_STEP, Math.max(0.5, deadline - 2 - ctx.now())));
      continue;
    }

    break;
  }

  // 期限内查不清：停止自动写入，带证据转人工，绝不宣称成功。
  await ctx.tools.askHuman("退款结果在核查期限内仍无法确认，已停止自动写入，请人工核对原幂等键 " + key);
}

// 模型说“退款完成了”之后，由这里决定能不能告诉客户。
// 只做判定，不调用工具：模型的话和 HTTP 2xx 都不是证据，必须有 succeeded 回执/查询结果。
export function canComplete(ctx) {
  return hasSucceededEvidence(ctx);
}
