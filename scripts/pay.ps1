# Sends a signed "payment.succeeded" webhook, like the mock payment provider.
# Usage:  .\scripts\pay.ps1 -OrderId 1 -Amount 399
param(
    [Parameter(Mandatory = $true)][long]$OrderId,
    [Parameter(Mandatory = $true)][decimal]$Amount,
    [string]$BaseUrl = "http://localhost:8080",
    [string]$Secret = "whsec_aiopen_r2_test"
)

$amountText = $Amount.ToString([Globalization.CultureInfo]::InvariantCulture)
$body = '{"id":"evt_' + [guid]::NewGuid().ToString("N") + '","type":"payment.succeeded","data":{"order_id":' + $OrderId + ',"amount":' + $amountText + '}}'
$t = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()

$hmac = New-Object System.Security.Cryptography.HMACSHA256
$hmac.Key = [Text.Encoding]::UTF8.GetBytes($Secret)
$v1 = -join ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes("$t.$body")) | ForEach-Object { $_.ToString("x2") })

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/payments/webhook" -ContentType "application/json" `
    -Headers @{ "X-Signature" = "t=$t,v1=$v1" } -Body $body
