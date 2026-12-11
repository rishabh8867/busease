# Pretends to be Razorpay's server and sends a signed "payment.captured" webhook to YOUR local app.
# Use it to test the webhook path and idempotency without a public URL.
#
# Usage (PowerShell, from the folder with this file):
#   .\send-test-webhook.ps1 -OrderId order_XXXXXXXX
# Run the SAME command twice. The second run must NOT change anything (check the app log).
#
# -Secret must equal razorpay.webhook-secret in application.properties.
param(
    [Parameter(Mandatory = $true)][string]$OrderId,
    [string]$PaymentId = "pay_TEST000000001",
    [string]$Secret = "busease_webhook_secret_123",
    [string]$Url = "http://localhost:8080/api/payments/webhook"
)

$body = '{"event":"payment.captured","payload":{"payment":{"entity":{"id":"' + $PaymentId + '","order_id":"' + $OrderId + '"}}}}'
$bytes = [System.Text.Encoding]::UTF8.GetBytes($body)

# Same math Razorpay does: HMAC-SHA256 of the raw body, keyed with the webhook secret, as hex.
$hmac = New-Object System.Security.Cryptography.HMACSHA256
$hmac.Key = [System.Text.Encoding]::UTF8.GetBytes($Secret)
$hash = $hmac.ComputeHash($bytes)
$signature = ($hash | ForEach-Object { $_.ToString("x2") }) -join ""

Write-Host "Sending webhook for order $OrderId ..."
Invoke-RestMethod -Method Post -Uri $Url -Body $bytes -ContentType "application/json" `
    -Headers @{ "X-Razorpay-Signature" = $signature; "X-Razorpay-Event-Id" = "evt_test_1" }
