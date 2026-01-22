# סקריפט הדגמה לשימוש ב-Customer Support Hub API
# PowerShell script for demonstrating API usage

Write-Host "=== Customer Support Hub - API Demo ===" -ForegroundColor Cyan
Write-Host ""

# 1. קבלת Token מ-Keycloak
Write-Host "1. קבלת Token מ-Keycloak..." -ForegroundColor Yellow
$tokenBody = @{
    grant_type = "password"
    client_id = "support-hub-client"
    username = "customer@example.com"
    password = "customer123"
} | ConvertTo-Json

try {
    $tokenResponse = Invoke-RestMethod -Uri "http://localhost:8180/realms/support-hub/protocol/openid-connect/token" `
        -Method Post `
        -ContentType "application/x-www-form-urlencoded" `
        -Body "grant_type=password&client_id=support-hub-client&username=customer@example.com&password=customer123"
    
    $token = $tokenResponse.access_token
    Write-Host "✓ Token התקבל בהצלחה!" -ForegroundColor Green
    Write-Host ""
} catch {
    Write-Host "✗ שגיאה בקבלת Token: $_" -ForegroundColor Red
    exit 1
}

# 2. קבלת פרופיל עצמי
Write-Host "2. קבלת פרופיל עצמי (GET /api/customers/me)..." -ForegroundColor Yellow
try {
    $headers = @{
        "Authorization" = "Bearer $token"
        "Content-Type" = "application/json"
    }
    
    $profile = Invoke-RestMethod -Uri "http://localhost:8080/api/customers/me" `
        -Method Get `
        -Headers $headers
    
    Write-Host "✓ פרופיל התקבל:" -ForegroundColor Green
    $profile | ConvertTo-Json -Depth 3
    Write-Host ""
} catch {
    Write-Host "✗ שגיאה בקבלת פרופיל: $_" -ForegroundColor Red
    Write-Host "ייתכן שהאפליקציה עדיין לא מוכנה. נסה שוב בעוד כמה שניות." -ForegroundColor Yellow
    Write-Host ""
}

# 3. יצירת כרטיס תמיכה
Write-Host "3. יצירת כרטיס תמיכה חדש (POST /api/tickets)..." -ForegroundColor Yellow
$ticketBody = @{
    subject = "בעיית התחברות"
    description = "אני לא מצליח להתחבר למערכת"
    priority = "HIGH"
} | ConvertTo-Json

try {
    $ticketResponse = Invoke-RestMethod -Uri "http://localhost:8080/api/tickets" `
        -Method Post `
        -Headers $headers `
        -Body $ticketBody
    
    Write-Host "✓ כרטיס נוצר בהצלחה!" -ForegroundColor Green
    $ticketResponse | ConvertTo-Json
    Write-Host ""
    Write-Host "הערה: הכרטיס יופיע ב-MongoDB תוך כ-1 שנייה (Event Processing)" -ForegroundColor Cyan
    Write-Host ""
} catch {
    Write-Host "✗ שגיאה ביצירת כרטיס: $_" -ForegroundColor Red
    Write-Host ""
}

# 4. רשימת כרטיסים
Write-Host "4. קבלת רשימת כרטיסים (GET /api/tickets)..." -ForegroundColor Yellow
Start-Sleep -Seconds 2  # ממתין לעיבוד Event
try {
    $tickets = Invoke-RestMethod -Uri "http://localhost:8080/api/tickets" `
        -Method Get `
        -Headers $headers
    
    Write-Host "✓ כרטיסים התקבלו:" -ForegroundColor Green
    $tickets.content | ConvertTo-Json -Depth 3
    Write-Host ""
} catch {
    Write-Host "✗ שגיאה בקבלת כרטיסים: $_" -ForegroundColor Red
    Write-Host ""
}

# 5. קבלת Token של Admin
Write-Host "5. קבלת Token של Admin..." -ForegroundColor Yellow
try {
    $adminTokenResponse = Invoke-RestMethod -Uri "http://localhost:8180/realms/support-hub/protocol/openid-connect/token" `
        -Method Post `
        -ContentType "application/x-www-form-urlencoded" `
        -Body "grant_type=password&client_id=support-hub-client&username=admin@example.com&password=admin123"
    
    $adminToken = $adminTokenResponse.access_token
    $adminHeaders = @{
        "Authorization" = "Bearer $adminToken"
        "Content-Type" = "application/json"
    }
    
    Write-Host "✓ Token של Admin התקבל!" -ForegroundColor Green
    Write-Host ""
} catch {
    Write-Host "✗ שגיאה בקבלת Token של Admin: $_" -ForegroundColor Red
    Write-Host ""
}

# 6. רשימת כל הלקוחות (Admin only)
Write-Host "6. רשימת כל הלקוחות (GET /api/customers) - Admin only..." -ForegroundColor Yellow
try {
    $customers = Invoke-RestMethod -Uri "http://localhost:8080/api/customers" `
        -Method Get `
        -Headers $adminHeaders
    
    Write-Host "✓ לקוחות התקבלו:" -ForegroundColor Green
    $customers.content | ConvertTo-Json -Depth 3
    Write-Host ""
} catch {
    Write-Host "✗ שגיאה בקבלת לקוחות: $_" -ForegroundColor Red
    Write-Host ""
}

Write-Host "=== סיום הדגמה ===" -ForegroundColor Cyan
Write-Host ""
Write-Host "לקבלת מידע נוסף, ראה: PROJECT_EXPLANATION_HE.md" -ForegroundColor Yellow
