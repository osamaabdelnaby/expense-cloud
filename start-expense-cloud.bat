@echo off
set "JAVA_HOME=C:\Users\Osama\Desktop\4th year\Architecture\jdk-17_windows-x64_bin\jdk-17.0.9"
set "PATH=%C:\Users\Osama\Desktop\4th year\Architecture\jdk-17_windows-x64_bin\jdk-17.0.9%\bin;%\Program Files\Java\jdk1.8.0_111C:\WINDOWS\system32;C:\Program Files\Java\jdk1.8.0_111\bin;C:\WINDOWS;C:\WINDOWS\System32\Wbem;C:\WINDOWS\System32\WindowsPowerShell\v1.0\;C:\WINDOWS\System32\OpenSSH\;C:\office 2024;C:\Users\Osama\Desktop\apache-maven-3.9.10\bin;C:\hadoop\bin;D:\Program Files\Git\cmd;C:\Program Files\WSL\;C:\Program Files\nodejs\;C:\Users\Osama\AppData\Local\Programs\Python\Python313\Scripts\;C:\Users\Osama\AppData\Local\Programs\Python\Python313\;C:\Users\Osama\AppData\Local\Programs\Python\Launcher\;C:\Users\Osama\AppData\Local\Microsoft\WindowsApps;;C:\Users\Osama\AppData\Local\Programs\DockerDesktop\resources\bin;C:\Users\Osama\AppData\Local\Programs\Microsoft VS Code\bin;C:\Users\Osama\AppData\Local\Programs\Microsoft VS Code\bin\copilot-shim;C:\Users\Osama\AppData\Roaming\npm%"
set "ROOT_DIR=C:\Users\Osama\Desktop\4th year\Architecture\Final project\expense-cloud"

start "service-employee (8071)" cmd /k cd /d "%C:\Users\Osama\Desktop\4th year\Architecture\Final project\expense-cloud%\service-employee" && java -jar target\service-employee-1.0-SNAPSHOT.jar
timeout /t 4 /nobreak >nul

start "service-budget (8081)" cmd /k cd /d "%C:\Users\Osama\Desktop\4th year\Architecture\Final project\expense-cloud%\service-budget" && java -jar target\service-budget-1.0-SNAPSHOT.jar
timeout /t 4 /nobreak >nul

start "service-claim (8091)" cmd /k cd /d "%C:\Users\Osama\Desktop\4th year\Architecture\Final project\expense-cloud%\service-claim" && java -jar target\service-claim-1.0-SNAPSHOT.jar
timeout /t 4 /nobreak >nul

start "api-gateway (7000)" cmd /k cd /d "%C:\Users\Osama\Desktop\4th year\Architecture\Final project\expense-cloud%\api-gateway" && java -jar target\api-gateway-1.0-SNAPSHOT.jar

echo All four services launched. Check http://localhost:8848/nacos for healthy instances.
