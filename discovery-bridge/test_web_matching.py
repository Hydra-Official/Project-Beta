"""Browser regression tests with local fixtures. Run after playwright install chromium."""
from pathlib import Path
import unittest
from urllib.parse import parse_qs, urlsplit

from playwright.sync_api import expect, sync_playwright


WEB = Path(__file__).with_name("web")
FIRST = dict(id="first", title="First", artist="Artist", duration_seconds=180)
GAP = dict(title="Missing", artist="Artist", duration_ms=171000)
LAST = dict(FIRST, id="last", title="Last")
PLAYLIST = dict(id="saved", name="Weekend", tracks=[FIRST, GAP, LAST, GAP])


class WebMatchingTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.runner = sync_playwright().start()
        cls.addClassCleanup(cls.runner.stop)
        cls.browser = cls.runner.chromium.launch()
        cls.addClassCleanup(cls.browser.close)

    def setUp(self):
        self.page = self.browser.new_page(has_touch=True)
        self.addCleanup(self.page.close)
        self.page.set_default_timeout(4000)
        self.page.route("**/*", self.route)
        # Exercise selection and navigation without loading or playing media.
        self.page.add_init_script("""(() => {
          HTMLMediaElement.prototype.play = async () => {}
          Object.defineProperty(HTMLMediaElement.prototype, 'src', {set() {}})
        })()""")
        self.page.goto("https://beta.test/#library")

    def route(self, route):
        url = urlsplit(route.request.url)
        if url.path == "/v1/catalog/home":
            return route.fulfill(json={"tracks": [FIRST, LAST] * 4, "playlists": [], "albums": []})
        if url.path == "/v1/catalog/search":
            query = parse_qs(url.query)["q"][0]
            if query == "offline":
                return route.fulfill(status=503, json={})
            return route.fulfill(json={"tracks": [FIRST] if query == "edited" else []})
        if url.path == "/v1/imports/spotify":
            return route.fulfill(json=dict(playlist_id="new", name="Imported", visible_items=1,
                                           total_items=1, tracks=[GAP]))
        if url.path == "/v1/catalog/match":
            return route.fulfill(json={"track": None})
        if url.path in ("/", "/player.js", "/icons.js", "/style.css", "/beta.svg"):
            return route.fulfill(path=WEB / (url.path[1:] or "index.html"))
        route.abort()

    def test_saved_playlist_on_mobile(self):
        page = self.page
        page.set_viewport_size({"width": 375, "height": 740})
        page.evaluate("p=>localStorage.setItem('pulse.playlists', JSON.stringify([p]))", PLAYLIST)
        page.reload()
        page.locator('#content a[href="#list/saved"]').click()
        expect(page.locator("#content [data-missing]")).to_have_count(0)
        expect(page.locator(".row b")).to_have_text(["First", "Last"])
        expect(page.locator(".playlist-count")).to_contain_text("2 songs")
        expect(page.locator("#show-missing")).to_have_text("2 need a match")
        page.click("#show-missing")
        expect(page.locator("#match-heading")).to_have_text("Needs a match (2)")
        page.locator("[data-missing='1']").click()
        expect(page.locator("#match-query")).to_have_value("Missing Artist")
        expect(page.locator("#match-status")).to_contain_text("No results")
        page.keyboard.press("Escape")
        expect(page.locator("[data-missing]")).to_have_count(2)
        page.locator("[data-missing='1']").click()
        page.fill("#match-query", "offline")
        expect(page.locator("#match-status")).to_contain_text("Retry")
        page.fill("#match-query", "edited")
        page.locator("[data-choice]").click()
        expect(page.locator("#match-heading")).to_have_text("Needs a match (1)")
        expect(page.locator("#missing-rows [data-missing='3']")).to_be_visible()
        expect(page.locator("#show-missing")).to_have_text("1 needs a match")
        page.reload()
        expect(page.locator("#show-missing")).to_have_text("1 needs a match")
        expect(page.locator(".row b")).to_have_text(["First", "First", "Last"])
        self.assertEqual(page.evaluate("JSON.parse(localStorage.getItem('pulse.playlists'))[0].tracks"),
                         [FIRST, FIRST, LAST, GAP])

    def test_new_import_with_no_initial_matches(self):
        page = self.page
        page.locator("header .import").click()
        page.fill("#link", "https://open.spotify.com/playlist/example")
        page.click("#import button[type=submit]")
        expect(page.locator("#content")).to_contain_text("No playable songs yet")
        expect(page.locator("#content [data-play]")).to_have_count(0)
        page.click("#show-missing")
        page.locator("[data-missing]").click()
        page.fill("#match-query", "edited")
        page.locator("[data-choice]").click()
        expect(page.locator(".row b")).to_have_text("First")
        expect(page.locator("#show-missing")).to_have_count(0)
        expect(page.locator("#match-dialog")).not_to_have_attribute("open", "")
        expect(page.locator(".actions [data-play]")).to_be_visible()
        page.reload()
        expect(page.locator(".row b")).to_have_text("First")

    def test_long_list_back_and_save_keep_place(self):
        page = self.page
        def wait_for_sheet():
            page.locator("#match-dialog").evaluate(
                "el=>Promise.all(el.getAnimations({subtree:true}).map(a=>a.finished))")

        page.evaluate("p=>localStorage.setItem('pulse.playlists', JSON.stringify([p]))",
                      dict(PLAYLIST, tracks=[GAP] * 60))
        page.reload()
        page.locator('#content a[href="#list/saved"]').click()
        page.click("#show-missing")
        wait_for_sheet()
        target = page.locator('[data-missing="33"]')
        target.evaluate("el => el.scrollIntoView({block:'center'})")
        scroll = page.eval_on_selector("#missing-rows", "el=>el.scrollTop")
        self.assertGreater(scroll, 0)
        target.click()
        page.click("#match-back")
        expect(target).to_be_visible()
        wait_for_sheet()
        self.assertEqual(page.eval_on_selector("#missing-rows", "el=>el.scrollTop"), scroll)
        target.click()
        page.fill("#match-query", "edited")
        page.click("[data-choice]")
        expect(page.locator("#match-heading")).to_have_text("Needs a match (59)")
        wait_for_sheet()
        self.assertEqual(page.eval_on_selector("#missing-rows", "el=>el.scrollTop"), scroll)
        self.assertEqual(page.evaluate("JSON.parse(localStorage.getItem('pulse.playlists'))[0].tracks[33]"), FIRST)

    def test_failed_save_keeps_search_and_original_entry(self):
        page = self.page
        page.evaluate("p=>localStorage.setItem('pulse.playlists', JSON.stringify([p]))", PLAYLIST)
        page.reload()
        page.locator('#content a[href="#list/saved"]').click()
        page.click("#show-missing")
        page.click("[data-missing='1']")
        page.fill("#match-query", "edited")
        page.evaluate("() => { Storage.prototype.setItem = () => {throw Error('full')} }")
        page.click("[data-choice]")
        expect(page.locator("#match-status")).to_contain_text("Couldn’t save")
        expect(page.locator("#match-query")).to_have_value("edited")
        page.click("#match-back")
        expect(page.locator("[data-missing]")).to_have_count(2)

    def swipe(self, x, y, dx, dy):
        session = self.page.context.new_cdp_session(self.page)
        for step in range(9):
            session.send("Input.dispatchTouchEvent", {
                "type": "touchMove" if step else "touchStart",
                "touchPoints": [{"x": x + dx * step / 8, "y": y + dy * step / 8}],
            })
        session.send("Input.dispatchTouchEvent", {"type": "touchEnd", "touchPoints": []})
        session.detach()

    def test_animated_player_keeps_short_drags_and_seeking_separate(self):
        page = self.page
        page.set_viewport_size({"width": 390, "height": 844})
        page.goto("https://beta.test/#home")
        page.locator("#now .item").tap()
        player = page.locator("#expanded-player")
        expect(player).to_be_visible()
        player.evaluate("el=>Promise.all(el.getAnimations({subtree:true}).map(a=>a.finished))")
        self.swipe(190, 260, 2, 42)
        expect(player).to_be_visible()
        self.swipe(190, 260, -39, 2)
        expect(page.locator("#now b")).to_have_text("First")
        seek = page.locator("#seek").bounding_box()
        self.swipe(seek["x"]+5, seek["y"]+seek["height"]/2, 145, 0)
        expect(page.locator("#now b")).to_have_text("First")
        self.swipe(190, 260, 3, 190)
        expect(player).not_to_be_visible()
        expect(page.locator("body > footer #now .item")).to_be_enabled()
        page.locator("#now .item").tap()
        expect(player).to_be_visible()
        page.keyboard.press("Escape")
        expect(player).not_to_be_visible()

    def test_mobile_swipes_and_carousel(self):
        page = self.page
        page.set_viewport_size({"width": 390, "height": 844})
        page.emulate_media(reduced_motion="reduce")
        self.swipe(80, 360, 205, 4)
        expect(page).to_have_url("https://beta.test/#search")
        self.swipe(80, 360, 205, 4)
        expect(page).to_have_url("https://beta.test/#home")
        expect(page.locator("#now b")).to_have_text("First")
        cards = page.locator(".cards")
        bounds = cards.bounding_box()
        self.swipe(310, bounds["y"]+65, -190, 0)
        expect(page).to_have_url("https://beta.test/#home")
        self.assertGreater(cards.evaluate("el=>el.scrollLeft"), 0)
        item = page.locator("#now .item").bounding_box()
        self.swipe(item["x"]+30, item["y"]+22, -2, -112)
        expect(page.locator("#expanded-player")).to_be_visible()
        self.swipe(310, 315, -175, 5)
        expect(page.locator("#now b")).to_have_text("Last")
        self.swipe(80, 315, 175, 5)
        expect(page.locator("#now b")).to_have_text("First")
        self.swipe(180, 260, 5, 188)
        expect(page.locator("#expanded-player")).not_to_be_visible()
        self.swipe(160, 740, -96, 4)
        expect(page.locator("#now b")).to_have_text("Last")
        expect(page.locator("#expanded-player")).not_to_be_visible()
        self.swipe(300, 245, -200, 2)
        expect(page).to_have_url("https://beta.test/#search")
        self.swipe(300, 320, -200, 2)
        expect(page).to_have_url("https://beta.test/#library")
