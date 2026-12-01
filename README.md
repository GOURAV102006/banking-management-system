<div align="center">

# Branchline

### Banking Management System

🌐 **[Open Live Website](https://banking-management-system-fefd.onrender.com)**

<p>
  <a href="#features">Features</a> ·
  <a href="#demo-walkthrough">Demo walkthrough</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#run-locally">Run locally</a>
</p>

<p>
  A Java and SQLite prototype for managing customers, opening bank accounts,
  and tracking transactions through a browser.
</p>

> The demo may take a few seconds to wake up on the first visit.

</div>

## Features

| Role | What you can do |
|---|---|
| **Customer** | Register, sign in, check personal balances, and view or print statements. |
| **Staff** | Add and update customer profiles, open and manage accounts, and process deposits, withdrawals, and transfers. |
| **Administrator** | Perform staff operations, create staff logins, link logins to existing customers, and back up or restore the database. |

### Banking operations

- Customer registration and authentication
- Customer profile management
- Savings and Current account management
- Unique 12-digit account numbers
- Deposit processing
- Withdrawal processing
- Fund transfers between accounts
- Balance enquiry
- Transaction history and account statements
- Statement printing and PDF saving
- Database backup and recovery
- Role-based access control
- Input validation and duplicate-record protection

Bank accounts receive a unique **12-digit account number** when staff or an administrator opens them. The application records amounts in integer paise, requires a zero balance before closing an account, and commits a transfer's debit and credit together.

## Demo walkthrough

Sign in as an administrator and use fictional customer details.

| Step | Action | Expected result |
|---|---|---|
| 1 | Add two customers and open accounts with ₹1,000 and ₹250. | Each account receives a distinct 12-digit account number. |
| 2 | Deposit ₹100 into the first account, then withdraw ₹50. | The first account balance becomes ₹1,050. |
| 3 | Transfer ₹200 from the first account to the second. | The balances become ₹850 and ₹450. |
| 4 | Open Statements and filter the first account by **Transfer out**. | The ₹200 debit appears in the statement. |
| 5 | Click **Print / save PDF**. | The filtered account statement can be printed or saved as a PDF. |
| 6 | Try to withdraw ₹1,000 from the first account. | The transaction is rejected and the balance remains ₹850. |
| 7 | Create a database backup from Administration. | A recoverable backup is created. |
| 8 | Restore the backup after another transaction. | Earlier account records and balances are recovered. |

## How it works

```mermaid
flowchart LR
    Browser["Browser · HTML, CSS, JavaScript"] --> Server["Java HTTP server"]
    Server --> Banking["Banking operations"]
    Banking --> Storage[("SQLite via JDBC")]
```

| Path | Purpose |
|---|---|
| `src/bms/` | Java server, banking logic, validation, page rendering, and data access |
| `web/` | Website styles and browser scripts |
| `lib/` | SQLite JDBC and logging dependencies |
| `tests/` | Browser acceptance tests |
| `Dockerfile` | Compiles the source and runs the application on Render |
| `README.md` | Project documentation and setup instructions |

## Run locally

Install **JDK 17 or newer**.

Open the project folder in VS Code, open a PowerShell terminal, and run:

```powershell
New-Item -ItemType Directory -Force build | Out-Null
javac --release 17 -encoding UTF-8 -d build (Get-ChildItem .\src\bms\*.java).FullName
java -cp "build;lib/*" bms.Main
```

Open the local website:

[http://127.0.0.1:8080](http://127.0.0.1:8080)

On the first launch with an empty database, the terminal displays the generated password for the `admin` account.

## Hosted deployment

The live application is hosted on Render:

**[https://banking-management-system-fefd.onrender.com](https://banking-management-system-fefd.onrender.com)**

The hosted deployment has a separate administrator password. It is generated during the first deployment and can be found in the Render service logs after the line:

```text
First launch administrator: admin   Password:
```

The free hosting service may take a few seconds to wake up after inactivity. Because the free service uses temporary local storage, SQLite demo records can reset after certain restarts or redeployments. Use fictional customer information for demonstrations.

## Security and validation

- Passwords are stored using salted PBKDF2 hashing.
- SQL operations use prepared statements.
- Customer and staff access is separated by role.
- Customers can access only their own accounts and statements.
- Duplicate usernames, phone numbers, and email addresses are rejected.
- Withdrawals are rejected when the available balance is insufficient.
- Transfers are processed as a single database transaction.
- Closed accounts cannot receive deposits or withdrawals.
- Account closure requires a zero balance.
- Repeated financial form submissions are prevented with transaction tokens.

## Project structure

```text
banking-management-system/
├── src/
│   └── bms/
│       ├── Bank.java
│       ├── Db.java
│       ├── Inputs.java
│       ├── Main.java
│       └── Pages.java
├── web/
│   ├── style.css
│   └── ui.js
├── lib/
│   ├── sqlite-jdbc-3.46.1.0.jar
│   ├── slf4j-api-2.0.13.jar
│   └── slf4j-nop-2.0.13.jar
├── tests/
├── Dockerfile
├── build.bat
├── start.bat
├── start.sh
├── README.md
└── .gitignore
```

## Testing

The project includes browser acceptance tests covering:

- User registration and login
- Customer management
- Account creation and account closure
- Deposits and withdrawals
- Fund transfers
- Balance enquiry
- Transaction history and date filtering
- Access control
- Backup and recovery
- Rejection of invalid transactions

## Technologies used

- Java 17+
- SQLite
- SQLite JDBC
- HTML
- CSS
- JavaScript
- Java HTTP Server
- Docker
- Render
- GitHub

## Project information

**Project:** Banking Management System  
**Project name:** Branchline  
**Student:** Gourav Gupta  
**Course:** Software Engineering Mini-Project  

---

⭐ **[Visit the live Banking Management System](https://banking-management-system-fefd.onrender.com)**
