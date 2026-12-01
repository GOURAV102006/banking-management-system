# Banking Management System (BMS)
Branchline is a single-computer banking prototype for the SRS demonstration. It runs a Java HTTP server on the loopback interface, serves HTML forms and CSS, and persists records in SQLite through JDBC. Amounts are in Indian rupees.

## Start on Windows
1. Extract the entire ZIP. Keep app.jar, web and lib together.
2. Open Command Prompt and run `java -version`. Use a 64-bit Java 17 or newer installation. JDK 21 is a suitable choice.
3. Double-click **start.bat**. On the first launch the window prints the **admin** password. Save it privately before closing the window. Later launches reuse the same database.
4. Keep the window open. Visit **http://127.0.0.1:8080** in your browser. Sign in with username **admin** and the generated password.
5. Stop the server with Ctrl+C. Restart it from the same extracted folder to continue with your saved records.

The release includes the compiled Java app and all required JDBC jars. It works offline after Java is installed. On Linux or macOS use `sh start.sh`. If port 8080 is busy, in Windows Command Prompt run `set BMS_PORT=8081`, then `start.bat`, and use port 8081 in the browser.

## Five-minute demonstration
Use fictional details. The following amounts give exact expected results.

| Step | What to do | What to show |
|---|---|---|
| 1 | In Customers, add Asha Rao and Dev Sen with distinct emails, addresses and 10-digit phone numbers. Edit Dev’s address. | Both customer IDs persist. A duplicate email is rejected. |
| 2 | In Accounts, open a Savings account for Asha with ₹1,000 and a Current account for Dev with ₹250. Note the assigned numbers. | Opening deposits appear in the ledger. Use Manage to change an account type. |
| 3 | In Teller desk, deposit ₹100 into Asha’s account and withdraw ₹50. | Asha now has ₹1,050. Attempting to withdraw ₹2,000 is rejected. |
| 4 | Transfer ₹200 from Asha to Dev. | Confirmation shows ₹850 and ₹450. Their combined balance stays ₹1,300. Both statement entries share a transfer reference. |
| 5 | In Accounts, look up Asha’s account number. In Statements, select it and filter by Transfer out and today’s date. | Show ₹850 and the ₹200 debit. Use Print / save PDF to generate a statement. |
| 6 | Try closing Dev’s account. Then open a separate account with ₹0 and close that account. | The funded account stays active. The empty account closes. |
| 7 | In Administration, create a backup. Deposit another ₹10 into Asha’s account. Restore the backup and sign in again. | Asha’s balance returns from ₹860 to ₹850. A safety copy of the pre-restore state is available. |
| 8 | In Administration, link a new customer login to Asha. Sign out and use that login. | Her profile, balances and statements appear. Dev’s account is inaccessible. |

Registration can also be demonstrated from the sign-in page. It creates a customer profile and login together. A staff member opens accounts for the registered customer. To enable a login for someone already in the customer directory, use the administrator’s link-login form instead.

## Functional coverage
| SRS | Screen | Implemented behavior |
|---|---|---|
| 3.2.1 User management | Sign in, Register, Administration | Unique usernames, salted password hashes, sessions, sign-out, administrator-created staff and linked customer logins. |
| 3.2.2 Customer management | Customers | Create, retrieve and edit profiles. Required fields, phone format, email format and unique email/phone are validated. |
| 3.2.3 Bank accounts | Accounts | Open, view, change type and close. Each account has a generated number. Customer must exist. Closure requires zero balance. |
| 3.2.4 Deposit | Teller desk | Validate active account and amount, credit balance and insert ledger entry together. |
| 3.2.5 Withdrawal | Teller desk | Check available funds and account status, debit balance and record the withdrawal. |
| 3.2.6 Transfer | Teller desk | Validate different registered active accounts. Debit, credit and ledger entries commit together or roll back together. |
| 3.2.7 Balance enquiry | Accounts | Look up an account number with role and customer ownership checks. |
| 3.2.8 Reporting | Statements | Filter by account, transaction type and inclusive dates. See signed changes, running balances, references, and print or save the statement as PDF through the browser. |
| 3.2.9 Data management | Administration | File-backed SQLite, parameterized SQL, database constraints, administrator-only snapshot and restore, backup integrity check and session invalidation after restore. |

## Roles and local files
- **Admin** manages staff and customer logins, performs teller operations and manages backups.
- **Staff** manages customers and accounts, performs teller operations and generates statements.
- **Customer** sees their own profile, accounts, balances and statements. Cash handling and transfers are staff-assisted in this branch workflow.
- The database is **data/branch.db**. Backups are under **data/backups/**. Override the data directory with BMS_DATA before starting. Sessions expire after 30 minutes of inactivity or a restart.
- Local database and backup files contain readable customer records. Use fictional data for the demo and keep these files and passwords out of GitHub. The application listens only on this computer.

## Non-functional acceptance
| SRS | Evidence and remaining check |
|---|---|
| Correctness | Tests exercise decimal amounts, rejected withdrawals, closed accounts and failed transfers. The database stores integer paise. |
| Portability | Java 17-compatible bytecode, SQLite JDBC native libraries and a Windows launcher are included. Tested on Linux with Java 21. Run the demo on Windows 10 and Windows 11 to record the specified OS results. |
| Efficiency | In the packaged build’s local single-user browser test, 10 teller submissions including error paths took a median 0.116 s and maximum 0.159 s from submit to page load. Repeat on the demonstration laptop to confirm the two-second target there. |
| Usability | Give 10 first-time testers the tasks of finding an account, making a deposit and retrieving a statement with the correct role. Record unaided completion. At least 9 of 10 should complete all three. Human completion rate is pending. |
| Reusability | Db shares connection and prepared-query helpers. Inputs shares validation, password and output-escaping routines. Pages shares form and table components. |
| Reliability | One SQL transaction covers both sides of a transfer. Form tokens prevent repeated financial submissions. Browser tests force a failure on the receiving account after the debit step, check the original balance and restore a snapshot after a later deposit. |
| Maintainability | Main handles HTTP and sessions, Bank handles business operations, Db handles persistence, Inputs handles validation and Pages renders screens. CSS and browser actions are separate files. Rerun acceptance tests after changes. |

## Source, rebuild and tests
Open the BMS folder in VS Code. Java sources are in src/bms. On Windows, **build.bat** requires a JDK with javac and jar on PATH. Run it after changing Java sources, then start.bat. CSS and JavaScript live in web. SQLite JDBC 3.46.1.0 and SLF4J API/NOP 2.0.13 are included in lib.

The optional automated browser suite uses Python 3, Playwright and Chromium. With Python installed, run the following from the BMS folder:
```
python -m pip install playwright
python -m playwright install chromium
python tests/browser_acceptance.py
```
The test starts its own server on a free port with a temporary database and exits after checking all nine modules. To use an existing Chromium executable, set BMS_TEST_BROWSER to its full path.

## GitHub submission
Create a GitHub repository for BMS and upload this project's files, including app.jar, lib, web, src, launchers, tests and README.md. Exclude data, backups and personal credentials. The source repository is the link for your submission. Paste its actual URL into a plain-text file named **BMS.txt**. GitHub Pages alone cannot execute the Java server. Demonstrate the running app locally with start.bat.
