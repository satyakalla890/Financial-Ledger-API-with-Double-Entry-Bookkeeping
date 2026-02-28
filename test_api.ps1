Write-Output "1. Create Source Account"
$res1 = curl.exe -s -X POST http://localhost:8080/accounts -H "Content-Type: application/json" -d '{"userId": "user-A", "type": "CHECKING", "currency": "USD"}'
Write-Output $res1
Write-Output ""

Write-Output "2. Create Destination Account"
$res2 = curl.exe -s -X POST http://localhost:8080/accounts -H "Content-Type: application/json" -d '{"userId": "user-B", "type": "SAVINGS", "currency": "USD"}'
Write-Output $res2
Write-Output ""

Write-Output "3. Simulate a Deposit (Fund the Source Account)"
$res3 = curl.exe -s -X POST http://localhost:8080/deposits -H "Content-Type: application/json" -d '{"accountId": 1, "amount": 1000.00, "description": "Initial Salary Deposit"}'
Write-Output $res3
Write-Output ""

Write-Output "4. Execute a Transfer (Double-Entry Bookkeeping Trigger)"
$res4 = curl.exe -s -X POST http://localhost:8080/transfers -H "Content-Type: application/json" -d '{"sourceAccountId": 1, "destinationAccountId": 2, "amount": 250.00, "description": "Rent Payment"}'
Write-Output $res4
Write-Output ""

Write-Output "5. Verify Account Balances (Calculated from Ledger)"
Write-Output "Source Account 1:"
$res5a = curl.exe -s -X GET http://localhost:8080/accounts/1
Write-Output $res5a
Write-Output "Destination Account 2:"
$res5b = curl.exe -s -X GET http://localhost:8080/accounts/2
Write-Output $res5b
Write-Output ""

Write-Output "6. View Immutable Ledger History for Account 1"
$res6 = curl.exe -s -X GET http://localhost:8080/accounts/1/ledger
Write-Output $res6
Write-Output ""

Write-Output "7. Simulate a Withdrawal from Account 2"
$res7 = curl.exe -s -X POST http://localhost:8080/withdrawals -H "Content-Type: application/json" -d '{"accountId": 2, "amount": 50.00, "description": "ATM Withdrawal"}'
Write-Output $res7
Write-Output ""

Write-Output "8. Test Negative Balance Prevention (Should Fail with HTTP 422)"
$res8 = curl.exe -s -w "\nHTTP Code: %{http_code}" -X POST http://localhost:8080/transfers -H "Content-Type: application/json" -d '{"sourceAccountId": 1, "destinationAccountId": 2, "amount": 9999.00, "description": "Attempted Overdraft"}'
Write-Output $res8

