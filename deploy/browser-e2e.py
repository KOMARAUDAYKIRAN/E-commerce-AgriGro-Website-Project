"""Browser journeys for an isolated, EMPTY Compose test stack only.

Never run this against a development or live database. The test creates fixture
accounts/orders, promotes its own new admin and shortens its own auction using
the disposable database console. All marketplace interactions use the real UI/API.
"""
import datetime as dt
import os
import re
import struct
import subprocess
import time
import urllib.request
import uuid
import zlib
from playwright.sync_api import sync_playwright, expect

if os.getenv("COMPOSE_PROJECT_NAME") != "agrigrobrowserci" or os.getenv("AGRIGRO_DISPOSABLE_BROWSER_TEST") != "yes":
    raise SystemExit("Refusing to run: use only the isolated browser test workflow.")

CUSTOMER = "http://127.0.0.1:" + os.getenv("CUSTOMER_PORT", "8080")
ADMIN = "http://127.0.0.1:" + os.getenv("ADMIN_PORT", "8081")
expect.set_options(timeout=20000)
RUN = uuid.uuid4().hex[:10]
PASSWORD = "Browser-test-only-" + uuid.uuid4().hex
ADMIN_USER = "admin-" + RUN
FARMER = "farmer-" + RUN
BUYER = "buyer-" + RUN
PRODUCT = "Browser crop " + RUN
HARVEST = "Future harvest " + RUN
AUCTION = "Browser auction " + RUN

def sql(statement):
    result = subprocess.run(
        ["docker", "compose", "exec", "-T", "db", "sh", "-c",
         'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" -D "$MYSQL_DATABASE" -NB'],
        input=statement, capture_output=True, text=True, check=True
    )
    return result.stdout.strip()

def wait_ready():
    for _ in range(90):
        try:
            with urllib.request.urlopen(CUSTOMER + "/api/health", timeout=5) as response:
                if response.status == 200:
                    return
        except OSError:
            pass
        time.sleep(2)
    raise AssertionError("Compose deployment did not become healthy")

def png_fixture():
    def chunk(kind, payload):
        return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))
    header = struct.pack(">IIBBBBB", 2, 2, 8, 2, 0, 0, 0)
    pixels = (b"\x00" + b"\x40\xa0\x50" * 2) * 2
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b"")

def page_for(browser, width, height=850):
    ctx = browser.new_context(viewport={"width":width,"height":height}, color_scheme="light")
    # Critical app journeys should not depend on third-party image/font/CDN availability.
    def route_handler(route):
        url = route.request.url
        if url.startswith(CUSTOMER + "/") or url.startswith(ADMIN + "/"):
            route.continue_()
        else:
            route.abort()
    ctx.route("**/*", route_handler)
    page = ctx.new_page()
    page.set_default_timeout(20000)
    page.on("dialog", lambda dialog: dialog.accept())
    return ctx, page

def goto(page, url):
    response = page.goto(url, wait_until="domcontentloaded")
    assert response and response.ok, "Could not load " + url

def no_horizontal_overflow(page, context):
    measured = page.evaluate("({actual:document.documentElement.scrollWidth,width:window.innerWidth})")
    assert measured["actual"] <= measured["width"] + 1, (context, measured)

def signup(page, username):
    goto(page, CUSTOMER + "/signup.html")
    page.locator("#email").fill(username + "@example.invalid")
    page.locator("#username").fill(username)
    page.locator("#password").fill(PASSWORD)
    page.locator("#confirm-password").fill(PASSWORD)
    no_horizontal_overflow(page, "signup")
    page.get_by_role("button", name="Sign Up", exact=True).click()
    expect(page).to_have_url(re.compile(r"/login\.html$"), timeout=20000)

def login(page, username):
    goto(page, CUSTOMER + "/login.html")
    page.locator("#username").fill(username)
    page.locator("#password").fill(PASSWORD)
    no_horizontal_overflow(page, "login")
    page.get_by_role("button", name="Sign in", exact=True).click()
    expect(page).to_have_url(re.compile(r"/landing\.html$"), timeout=20000)
    expect(page.locator("#authButton")).to_have_text("Sign out")

def card(page, selector, title):
    return page.locator(selector).filter(has=page.get_by_role("heading", name=title, exact=True))

def check_image(container):
    image = container.locator("img")
    expect(image).to_be_visible()
    image.scroll_into_view_if_needed()
    image.evaluate("(img) => img.decode()")

def admin_nav(page, label):
    menu = page.get_by_role("button", name="Open navigation")
    menu.click()
    expect(menu).to_have_attribute("aria-expanded", "true")
    page.locator(".sidebar-nav").get_by_text(label, exact=True).click()
    expect(menu).to_have_attribute("aria-expanded", "false")

wait_ready()
assert sql("SELECT COUNT(*) FROM users;") == "0", "Refusing to run against a non-empty database"
errors = []
with sync_playwright() as pw:
    browser = pw.chromium.launch()
    owner_ctx, owner = page_for(browser, 1280)
    buyer_ctx, buyer = page_for(browser, 320)
    admin_ctx, admin = page_for(browser, 390)
    for label,page in [("farmer",owner),("buyer",buyer),("admin",admin)]:
        page.on("pageerror", lambda error, label=label: errors.append(label + ": " + str(error)))

    # Provision only the test-created administrator, using the private disposable DB.
    signup(owner, ADMIN_USER)
    assert sql("UPDATE users SET role='ADMIN',auth_version=auth_version+1 WHERE username='" + ADMIN_USER +
               "' AND role='BUYER'; SELECT ROW_COUNT();") == "1"
    goto(admin, ADMIN + "/")
    admin.get_by_label("Username").fill(ADMIN_USER)
    admin.get_by_label("Password").fill(PASSWORD)
    admin.get_by_role("button", name="Sign in", exact=True).click()
    expect(admin.get_by_role("heading", name="Dashboard", exact=True)).to_be_visible()
    no_horizontal_overflow(admin, "admin dashboard mobile")
    admin_nav(admin,"Users")
    expect(admin.get_by_role("heading",name="Users",exact=True)).to_be_visible()
    admin.get_by_role("button",name="Add User",exact=True).click()
    dialog = admin.get_by_role("dialog",name="Add New User")
    expect(dialog).to_be_visible()
    expect(dialog.get_by_label("Username")).to_be_focused()
    no_horizontal_overflow(admin, "admin user modal mobile")
    dialog.get_by_label("Username").fill(FARMER)
    dialog.get_by_label("Email").fill(FARMER+"@example.invalid")
    dialog.get_by_label("Password").fill(PASSWORD)
    dialog.get_by_label("Role").select_option("FARMER")
    dialog.get_by_role("button",name="Add User",exact=True).click()
    expect(admin.get_by_role("status")).to_have_text("Account saved.")
    expect(admin.get_by_role("row").filter(has_text=FARMER)).to_contain_text("FARMER")
    print("PASS: admin login, mobile drawer, accessible modal and real farmer provisioning", flush=True)

    # Farmer product management and image-backed future harvest and auction.
    login(owner, FARMER)
    goto(owner,CUSTOMER+"/FarmerProducts.html")
    expect(owner.locator("#farmer-area")).to_be_visible()
    owner.get_by_label("Product name").fill(PRODUCT)
    owner.get_by_label("Description").fill("Fresh locally grown produce")
    owner.get_by_label("Price (₹)").fill("25.50")
    owner.get_by_label("Stock units").fill("8")
    owner.get_by_role("button",name="Save product").click()
    expect(owner.locator("#message")).to_have_text("Product saved.")
    listed = card(owner,"#products article",PRODUCT)
    expect(listed).to_contain_text("Stock: 8")
    listed.get_by_role("button",name="Edit",exact=True).click()
    owner.get_by_label("Stock units").fill("10")
    owner.get_by_role("button",name="Save product").click()
    expect(owner.locator("#message")).to_have_text("Product saved.")
    expect(listed).to_contain_text("Stock: 10")

    goto(owner,CUSTOMER+"/Preorder.html")
    expect(owner.locator("#uploadForm")).to_be_visible()
    owner.get_by_label("Product name").fill(HARVEST)
    owner.get_by_label("Expected price (₹)").fill("18.25")
    owner.get_by_label("Expected harvest date").fill((dt.date.today()+dt.timedelta(days=30)).isoformat())
    owner.get_by_label("Description").fill("A future harvest fixture")
    file = {"name":"crop.png","mimeType":"image/png","buffer":png_fixture()}
    owner.locator("#image").set_input_files(file)
    owner.get_by_role("button",name="Publish listing").click()
    expect(owner.locator("#message")).to_have_text("Harvest listing published.")
    harvested = card(owner,"#productList article",HARVEST)
    expect(harvested).to_contain_text("Your harvest listing")
    check_image(harvested)
    goto(owner,CUSTOMER+"/auction.html")
    expect(owner.locator("#auctionForm")).to_be_visible()
    owner.get_by_label("Title",exact=True).fill(AUCTION)
    owner.get_by_label("Starting price (₹)").fill("100.00")
    owner.locator("#imageFile").set_input_files(file)
    owner.get_by_role("button",name="Create auction").click()
    expect(owner.locator("#message")).to_have_text("Auction created.")
    listed_auction = card(owner,"#auctionList article",AUCTION)
    expect(listed_auction).to_contain_text("Your auction")
    expect(listed_auction.get_by_role("button",name="Place bid")).to_have_count(0)
    check_image(listed_auction)
    print("PASS: farmer UI creates/edits stock, uploads harvest and auction images, prevents owner self-bidding", flush=True)

    # Buyer mobile sign-up, functional menu, catalog, cart quantity, checkout.
    signup(buyer, BUYER)
    login(buyer, BUYER)
    menu = buyer.get_by_role("button",name="Menu",exact=True)
    expect(menu).to_be_visible()
    menu.click()
    expect(menu).to_have_attribute("aria-expanded","true")
    buyer.get_by_role("navigation",name="Main navigation").get_by_role("link",name="Shop",exact=True).click()
    expect(buyer).to_have_url(re.compile(r"/product-catalog\.html$"))
    buyer.get_by_role("searchbox",name="Search products").fill(PRODUCT)
    product = card(buyer,"#product-grid article",PRODUCT)
    expect(product).to_be_visible()
    no_horizontal_overflow(buyer,"mobile product catalog")
    expect(card(buyer,"#product-grid article",HARVEST)).to_have_count(0)
    product.get_by_role("button",name="Add "+PRODUCT+" to cart").click()
    expect(buyer.locator("#catalog-cart-status")).to_contain_text("added to cart.")
    buyer.get_by_role("link",name="View My Cart").click()
    row = buyer.locator("#cart-items tr").filter(has_text=PRODUCT)
    expect(row).to_be_visible()
    no_horizontal_overflow(buyer,"mobile cart with data")
    row.get_by_role("button",name="Increase "+PRODUCT+" quantity").click()
    expect(row.locator(".quantity-value")).to_have_text("2")
    expect(buyer.locator("#total-amount")).to_contain_text("51.00")
    buyer.get_by_role("button",name="Place Order").click()
    expect(buyer).to_have_url(re.compile(r"/OrderConfirmation\.html\?id=\d+$"))
    order_url = buyer.url
    order_id = order_url.split("id=")[1]
    expect(buyer.locator("#receipt")).to_be_visible()
    expect(buyer.locator("#payment-status")).to_contain_text("unpaid")
    expect(buyer.locator("#order-total")).to_contain_text("51.00")
    no_horizontal_overflow(buyer,"mobile receipt")
    buyer.get_by_role("link",name="My orders",exact=True).click()
    expect(buyer.get_by_role("heading",name="Order #"+order_id)).to_be_visible()
    no_horizontal_overflow(buyer,"mobile order history")
    goto(owner,order_url)
    expect(owner.locator("#status")).to_have_text("Order could not be retrieved.")
    expect(owner.locator("#receipt")).to_be_hidden()
    print("PASS: mobile registration, navigation, catalog, cart quantity, unpaid checkout, private order history", flush=True)

    admin_nav(admin,"Orders")
    order_row = admin.get_by_role("row").filter(has_text="#"+order_id)
    expect(order_row).to_contain_text(BUYER)
    no_horizontal_overflow(admin,"mobile orders table")
    for label in ["Processing","Shipped","Delivered"]:
        order_row.get_by_role("button",name="Mark "+label).click()
        expect(admin.get_by_role("status")).to_contain_text("updated to "+label)
    expect(order_row).to_contain_text("unpaid")
    goto(buyer,order_url)
    expect(buyer.locator("#fulfillment-status")).to_have_text("Fulfillment: Delivered")
    expect(buyer.locator("#payment-status")).to_contain_text("unpaid")
    goto(owner,CUSTOMER+"/FarmerProducts.html")
    expect(card(owner,"#products article",PRODUCT)).to_contain_text("Stock: 8")
    print("PASS: administrator advances all fulfillment stages, buyer sees delivery and correct unpaid/stock state", flush=True)

    # Reservations and bidding in actual buyer/farmer sessions.
    buyer.set_viewport_size({"width":390,"height":844})
    goto(buyer,CUSTOMER+"/Preorder.html")
    harvest = card(buyer,"#productList article",HARVEST)
    expect(harvest).to_be_visible()
    check_image(harvest)
    expect(buyer.locator("#uploadForm")).to_be_hidden()
    harvest.get_by_role("button",name="Reserve",exact=True).click()
    expect(buyer.locator("#message")).to_contain_text("Reservation confirmed")
    reserved = card(buyer,"#preorderList article",HARVEST)
    expect(reserved).to_contain_text("Reserved · unpaid")
    reserved.get_by_role("button",name="Cancel reservation").click()
    expect(buyer.locator("#message")).to_have_text("Reservation cancelled.")
    expect(harvest).to_be_visible()
    no_horizontal_overflow(buyer,"mobile preorders")
    goto(buyer,CUSTOMER+"/auction.html")
    auction = card(buyer,"#auctionList article",AUCTION)
    expect(auction).to_be_visible()
    expect(buyer.locator("#auctionForm")).to_be_hidden()
    auction.get_by_label("Bid amount for "+AUCTION).fill("110.25")
    auction.get_by_role("button",name="Place bid").click()
    expect(buyer.locator("#message")).to_have_text("Bid accepted.")
    expect(auction).to_contain_text("You are currently leading.")
    no_horizontal_overflow(buyer,"mobile auction")
    # Test-only clock fixture for our auction: real scheduler must settle the winning bid.
    assert sql("UPDATE auction SET end_time='2000-01-01 00:00:00' WHERE title='"+AUCTION+
               "' AND status='ONGOING'; SELECT ROW_COUNT();") == "1"
    deadline = time.monotonic()+100
    while True:
        goto(buyer,CUSTOMER+"/won.html")
        expect(buyer.locator("#message")).to_contain_text("winning auction(s).")
        win = card(buyer,"#wonList article",AUCTION)
        if win.count():
            expect(win).to_contain_text("110.25")
            expect(win).to_contain_text("Payment not available.")
            break
        if time.monotonic()>deadline:
            raise AssertionError("Auction scheduler did not settle the test auction")
        time.sleep(3)
    goto(owner,CUSTOMER+"/won.html")
    expect(owner.locator("#message")).to_have_text("0 winning auction(s).")
    print("PASS: real reservation/cancellation, bid, scheduler settlement and winner-only page", flush=True)

    # Admin blocks buyer, previously issued token cannot access history.
    admin_nav(admin,"Users")
    buyer_row = admin.get_by_role("row").filter(has_text=BUYER)
    expect(buyer_row).to_contain_text("active")
    buyer_row.get_by_role("button",name="Block",exact=True).click()
    expect(admin.get_by_role("status")).to_have_text("Account blocked.")
    goto(buyer,CUSTOMER+"/MyOrders.html")
    expect(buyer.locator("#orders-login")).to_be_visible()
    expect(buyer.locator("#orders-message")).to_contain_text("Sign in again")
    buyer_row.get_by_role("button",name="Unblock",exact=True).click()
    expect(admin.get_by_role("status")).to_have_text("Account active.")
    buyer.reload()
    expect(buyer.locator("#orders-login")).to_be_visible()
    login(buyer, BUYER)
    goto(buyer,CUSTOMER+"/MyOrders.html")
    expect(buyer.get_by_role("heading",name="Order #"+order_id)).to_be_visible()
    assert not errors, errors
    print("PASS: blocking and unblocking revoke old browser sessions; fresh sign-in restores authorized access; no uncaught JS errors", flush=True)
    owner_ctx.close()
    buyer_ctx.close()
    admin_ctx.close()
    browser.close()
