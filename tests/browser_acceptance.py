"""Run from any directory. Uses a fresh temporary database and Chromium."""
import os
import socket
import statistics
import subprocess
import tempfile
import time
from pathlib import Path

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1]
durations = []


def run(browser, base, password):
    page = browser.new_page()
    page.on("dialog", lambda d: d.accept())
    def visit(name):
        page.goto(base + "/?page=" + name)
    def submit(op, values, expected=None):
        form = page.locator(f"form:has(input[name=op][value='{op}'])")
        for k, v in values.items():
            el = form.locator(f"[name={k}]")
            if el.evaluate("e => e.tagName") == "SELECT":
                el.select_option(v)
            else:
                el.fill(v)
        start = time.perf_counter()
        form.locator('button').click()
        page.wait_for_load_state()
        if expected:
            assert expected in page.locator("body").inner_text(), page.locator("body").inner_text()
        if op in ('Deposit', 'Withdrawal', 'Transfer'):
            durations.append(time.perf_counter()-start)
    alice = dict(name="Asha Rao", address="Pune", email="asha@example.test", phone="9000000001")
    bob = dict(name="Dev Sen", address="Delhi", email="dev@example.test", phone="9000000002")
    visit("register")
    submit("register", dict(alice, username="asha", password="CustomerPass1"),"Registration complete")
    visit("register")
    submit("register", dict(bob,username="asha",password="OtherPass12"),"already exists")
    visit("login")
    submit("login",dict(username="admin",password="wrongpass"),"Invalid username or password")
    visit("login")
    submit("login",dict(username="admin",password=password),"Overview")
    visit("customers")
    submit("customer",bob,"Customer C2 saved")
    visit("customers&edit=2")
    submit("editCustomer",dict(address="Mumbai"),"Customer C2 saved")
    submit("customer",bob,"already exists")
    visit("accounts")
    submit("open",dict(customer="1",kind="Savings",amount="1000.10"),"₹1,000.10")
    submit("open",dict(customer="2",kind="Current",amount="250"),"₹250.00")
    submit("open",dict(customer="2",kind="Savings",amount="0"),"Account 3 opened")
    visit("accounts&edit=3")
    submit("close",{},"Closed")
    visit("accounts&edit=1")
    submit("editAccount",dict(kind="Current"),"updated")
    visit("accounts&edit=1")
    submit("close",{},"remaining balance")
    visit("teller")
    submit("Deposit",dict(id="1",amount="10.11"),"₹1,010.21")
    submit("Withdrawal",dict(id="1",amount="9.21"),"₹1,001.00")
    submit("Withdrawal",dict(id="1",amount="2000"),"Insufficient")
    visit("teller")
    submit("Transfer",dict(id="1",receiver="2",amount="1.01"),"₹251.01")
    # Inject values into normal forms to validate server-side enforcement.
    def extra(op, field, value):
        page.locator(f"form:has([value='{op}']) select[name={field}]").evaluate(
            "(e,v)=>e.add(new Option(v,v))", value)
    for dest, error in [('3','closed'),('999','not found'),('1','different accounts')]:
        visit("teller")
        if dest!='1':
            extra('Transfer','receiver',dest)
        submit("Transfer",dict(id="1",receiver=dest,amount="20"),error)
    visit("teller")
    extra('Deposit','id','3')
    submit('Deposit',dict(id='3',amount='1'),'closed')
    visit('teller')
    submit('Deposit',dict(id='1',amount='0'),'greater than zero')
    visit("accounts")
    assert "₹999.99" in page.locator("body").inner_text()
    visit("accounts&lookup=1")
    assert "Account 1" in page.locator("body").inner_text()
    visit("accounts&lookup=9999")
    assert "Record not found" in page.locator("body").inner_text()
    visit("history&id=1&kind=Transfer+out")
    assert page.locator('tbody tr').count()==1
    assert "₹999.99" in page.locator('tbody').inner_text()
    assert page.locator('#print').is_visible()
    assert page.pdf().startswith(b"%PDF")
    visit("history&from=2000-01-01&to=2000-01-02")
    assert "No records" in page.locator("tbody").inner_text()
    visit("history&from=2026-12-01&to=2026-01-01")
    assert "Start date" in page.locator('body').inner_text()
    visit("admin")
    submit("staff",dict(username="teller",password="StaffPass12"),"Staff access created")
    submit("customerLogin",dict(customer="2",username="dev",password="DevPass123"),"linked")
    submit("backup",{},"Backup created")
    visit("teller")
    submit("Deposit",dict(id="1",amount="10"),"₹1,009.99")
    visit("admin")
    submit("restore",{},"Database restored")
    submit("login",dict(username="teller",password="StaffPass12"),"Overview")
    visit("admin")
    assert "do not have access" in page.locator('body').inner_text()
    visit("accounts")
    assert "₹999.99" in page.locator('body').inner_text()
    submit("logout",{},"Welcome back")
    submit("login",dict(username="asha",password="CustomerPass1"),"₹999.99")
    visit("accounts")
    assert "Dev Sen" not in page.locator('body').inner_text()
    visit("accounts&lookup=2")
    assert "Record not found" in page.locator("body").inner_text()
    visit("history&id=2")
    assert "Record not found" in page.locator('body').inner_text()
    visit("teller")
    assert "do not have access" in page.locator('body').inner_text()
    page.close()


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp, socket.socket() as sock:
        sock.bind(('127.0.0.1',0))
        port = sock.getsockname()[1]
        sock.close()
        env = dict(os.environ,BMS_DATA=tmp,BMS_PORT=str(port))
        proc = subprocess.Popen(['java','-cp',f'app.jar{os.pathsep}lib/*','bms.Main'],cwd=ROOT,
                                env=env,stdout=subprocess.PIPE,text=True)
        try:
            password=proc.stdout.readline().split("Password: ")[1].strip()
            assert "Open http" in proc.stdout.readline()
            with sync_playwright() as pw:
                browser=pw.chromium.launch(executable_path=os.getenv("BMS_TEST_BROWSER") or None)
                run(browser,f'http://127.0.0.1:{port}',password)
                browser.close()
            print(f'PASS · {len(durations)} teller submissions · median {statistics.median(durations):.3f}s · maximum {max(durations):.3f}s')
        finally:
            proc.terminate()
            proc.wait()
