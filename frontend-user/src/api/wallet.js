import request from './request'

export function getWalletApi() {
  return request.get('/wallet')
}

export function rechargeWalletApi(amount) {
  return request.post('/wallet/recharge', { amount })
}

export function getWalletTransactionsApi() {
  return request.get('/wallet/transactions')
}
