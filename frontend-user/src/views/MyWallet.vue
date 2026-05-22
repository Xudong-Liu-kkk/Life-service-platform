<template>
  <div class="page">
    <van-nav-bar title="我的钱包" left-text="返回" left-arrow @click-left="$router.back()" />

    <div class="wallet-card">
      <span>可用余额</span>
      <strong>&yen;{{ money(wallet.balance) }}</strong>
    </div>

    <div class="section">
      <h3>充值金额</h3>
      <div class="amount-grid">
        <button
          v-for="item in presetAmounts"
          :key="item"
          class="amount-btn"
          :class="{ active: form.amount === String(item) }"
          @click="form.amount = String(item)"
        >
          &yen;{{ item }}
        </button>
      </div>
      <van-field v-model="form.amount" label="自定义" type="number" placeholder="请输入充值金额" />
      <van-button block round type="primary" :loading="loading" @click="handleRecharge">确认充值</van-button>
    </div>

    <div class="section transaction-section">
      <h3>钱包流水</h3>
      <van-loading v-if="transactionLoading" size="20" class="transaction-loading" />
      <van-empty v-else-if="transactions.length === 0" description="暂无钱包流水" />
      <div v-else class="transaction-list">
        <div v-for="item in transactions" :key="item.id" class="transaction-item">
          <div class="transaction-main">
            <strong>{{ item.remark || transactionTypeText(item.type) }}</strong>
            <span>{{ formatTime(item.createdAt) }}</span>
          </div>
          <div class="transaction-amount" :class="{ income: item.type === 1 || item.type === 3 }">
            <strong>{{ amountPrefix(item.type) }}&yen;{{ money(item.amount) }}</strong>
            <span>余额 &yen;{{ money(item.balanceAfter) }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { getWalletApi, getWalletTransactionsApi, rechargeWalletApi } from '../api/wallet'
import { toast, errorToast } from '../utils/toast'

const wallet = ref({ balance: 0 })
const loading = ref(false)
const transactionLoading = ref(false)
const transactions = ref([])
const presetAmounts = [50, 100, 200, 500]
const form = reactive({ amount: '100' })

onMounted(() => {
  loadWallet()
  loadTransactions()
})

async function loadWallet() {
  try {
    const res = await getWalletApi()
    wallet.value = res.data || { balance: 0 }
  } catch (err) {
    errorToast(err, '钱包加载失败')
  }
}

async function loadTransactions() {
  transactionLoading.value = true
  try {
    const res = await getWalletTransactionsApi()
    transactions.value = res.data || []
  } catch (err) {
    errorToast(err, '钱包流水加载失败')
  } finally {
    transactionLoading.value = false
  }
}

async function handleRecharge() {
  const amount = Number(form.amount)
  if (!amount || amount <= 0) {
    toast('请输入正确的充值金额')
    return
  }
  loading.value = true
  try {
    const res = await rechargeWalletApi(amount)
    wallet.value = res.data
    await loadTransactions()
    toast('充值成功')
  } catch (err) {
    errorToast(err, '充值失败')
  } finally {
    loading.value = false
  }
}

function money(value) {
  return Number(value || 0).toFixed(2)
}

function transactionTypeText(type) {
  return type === 1 ? '钱包充值' : type === 2 ? '订单支付' : type === 3 ? '订单退款' : '钱包流水'
}

function amountPrefix(type) {
  return type === 1 || type === 3 ? '+' : '-'
}

function formatTime(value) {
  if (!value) return ''
  return value.substring(0, 16).replace('T', ' ')
}
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; }
.wallet-card {
  margin: 16px;
  padding: 22px;
  border-radius: 12px;
  background: linear-gradient(135deg, #1f2937, #111827);
  color: #fff;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.wallet-card span { font-size: 13px; color: rgba(255,255,255,0.72); }
.wallet-card strong { font-size: 34px; letter-spacing: 0; }
.section { margin: 12px 16px; padding: 16px; background: #fff; border-radius: 10px; }
.section h3 { font-size: 16px; margin-bottom: 12px; }
.amount-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; margin-bottom: 12px; }
.amount-btn {
  height: 44px;
  border-radius: 8px;
  border: 1px solid #ebedf0;
  background: #fff;
  color: #323233;
  font-weight: 700;
}
.amount-btn.active { border-color: #1989fa; color: #1989fa; background: #ecf6ff; }
.transaction-section { margin-bottom: 20px; }
.transaction-loading { display: block; text-align: center; padding: 24px 0; }
.transaction-list { display: grid; gap: 0; }
.transaction-item {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid #f2f3f5;
}
.transaction-item:last-child { border-bottom: 0; }
.transaction-main,
.transaction-amount {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.transaction-main { min-width: 0; }
.transaction-main strong { font-size: 14px; color: #323233; }
.transaction-main span,
.transaction-amount span { font-size: 12px; color: #969799; }
.transaction-amount { flex-shrink: 0; text-align: right; color: #ee0a24; }
.transaction-amount.income { color: #07c160; }
.transaction-amount strong { font-size: 15px; }
</style>
