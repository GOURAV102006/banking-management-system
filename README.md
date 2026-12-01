<div align="center">Branchline
Banking Management System

A Java and SQLite prototype for managing customers, opening bank accounts, and tracking transactions through a browser.

Live website · Features · Demo walkthrough · Run locally
</div>Inside the branch
Role	What you can do
Customer	Register, sign in, check your own balances, and view or print statements.
Staff	Add and update customer profiles, open and manage accounts, and process deposits, withdrawals, and transfers.
Administrator	Perform staff operations, create staff logins, link logins to existing customers, and back up or restore the database.


Bank accounts get a unique 12-digit account number when staff or an administrator opens them. The app records amounts in integer paise, requires a zero balance to close an account, and commits a transfer's debit and credit together.
Demo walkthrough
Sign in as an administrator and use fictional customer details.
Step	Action	What to show
1	Add two customers and open their accounts with ₹1,000 and ₹250.	Each account has a distinct 12-digit number.
2	Deposit ₹100 into the first account, then withdraw ₹50.	Its balance is ₹1,050.
3	Transfer ₹200 from the first account to the second.	The balances are ₹850 and ₹450.
4	Open Statements and filter the first account by Transfer out.	The ₹200 debit appears. Use Print / save PDF to export the filtered statement.
5	Try to withdraw ₹1,000 from the first account.	The transaction is rejected and the balance stays at ₹850.


How it works
```mermaid
flowchart LR
    Browser["Browser · HTML, CSS, JavaScript"] --> Server["Java HTTP server"]
    Server --> Banking["Banking operations"]
    Banking --> Storage[("SQLite via JDBC")]
```
Path	Purpose
src/bms/	Java server, banking logic, validation, page rendering, and data access
web/	Styles and browser scripts
lib/	SQLite JDBC and logging dependencies
tests/	Browser acceptance tests
Dockerfile	Compiles the source and runs the app on Render


Run locally
Install JDK 17 or newer. From the project folder in VS Code's PowerShell terminal, run:
New-Item -ItemType Directory -Force build | Out-Null
javac --release 17 -encoding UTF-8 -d build (Get-ChildItem .\src\bms\*.java).FullName
java -cp "build;lib/*" bms.Main
Open http://127.0.0.1:8080. The first launch with an empty database prints the generated password for admin in the terminal. The hosted deployment generates its own password, available in its Render logs. Contact the project owner for a guided admin demo.

The live site runs on Render's free tier. It may take a moment to wake up, and its SQLite demo records can reset. Use fictional data.
Gourav Gupta · Software Engineering mini-project
