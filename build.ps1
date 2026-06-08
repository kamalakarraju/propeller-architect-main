# Full build: React UI + Spring Boot (Windows)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

Write-Host "Building React frontend..."
Set-Location frontend
npm install
npm run build
Set-Location ..

Write-Host "Building Spring Boot backend..."
Set-Location backend
mvn test package
Set-Location ..

Write-Host "Done. Run: java -jar backend/target/corporate-learning-tracker-0.1.0-SNAPSHOT.jar --spring.profiles.active=local"
