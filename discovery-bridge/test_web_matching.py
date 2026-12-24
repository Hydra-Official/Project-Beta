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
          Object.defineProperty(HTMLMediaElement.prototype, 'src', {set(value) {window.testSource=value}})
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
        if url.path in ("/", "/player.js", "/device.js", "/views.js", "/icons.js", "/style.css", "/beta.svg"):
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
        expect(page.locator("#import-dialog")).not_to_be_visible()
        expect(page.locator("#open-import")).to_be_visible()
        expect(page).to_have_url("https://beta.test/#library")
        page.click("#open-import")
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

    def test_import_continues_while_browsing(self):
        page = self.page
        held = []
        page.route("**/v1/catalog/match", lambda route: held.append(route))
        page.click("header .import")
        page.fill("#link", "https://open.spotify.com/playlist/example")
        page.click("#import button[type=submit]")
        expect(page.locator("#import-progress progress")).to_be_visible()
        page.click('nav a[href="#search"]')
        expect(page.locator("#status")).to_contain_text("Matching songs")
        held[0].fulfill(json={"track": FIRST})
        expect(page.locator("#open-import")).to_be_visible()
        expect(page).to_have_url("https://beta.test/#search")
        page.click("#open-import")
        expect(page.locator(".row b")).to_have_text("First")

    def test_swipe_search_song(self):
        page = self.page
        page.set_viewport_size({"width": 390, "height": 844})
        page.goto("https://beta.test/#search/edited")
        row = page.locator(".row").bounding_box()
        y = row["y"] + row["height"]/2
        for _ in range(2):
            self.swipe(270, y, -150, 0)
            expect(page).to_have_url("https://beta.test/#search/edited")
            expect(page.locator(".row [data-like]")).to_have_attribute("aria-pressed", "true")
        self.assertEqual(page.evaluate("JSON.parse(localStorage.getItem('pulse.likes'))"), [FIRST])
        self.swipe(98, y, 164, 0)
        expect(page).to_have_url("https://beta.test/#search/edited")
        expect(page.locator("#message")).to_contain_text("Added to queue")
        page.goto("https://beta.test/#queue")
        expect(page.locator(".row b")).to_have_text("First")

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

    def test_create_edit_and_add_to_playlist_on_mobile(self):
        page = self.page
        page.set_viewport_size({"width": 360, "height": 780})
        page.click("#content [data-create]")
        page.fill('#playlist-form input', 'Sunday')
        page.fill('#playlist-form textarea', 'Relax <after> work')
        page.click('#playlist-form button')
        expect(page.locator('h1')).to_have_text('Sunday')
        expect(page.locator('.record p')).to_have_text('Relax <after> work')
        page.click('#edit')
        page.fill('#playlist-form input', 'New name')
        page.click('#playlist-form button')
        expect(page.locator('h1')).to_have_text('New name')
        page.fill('#query', 'edited')
        page.click('.row [data-more]')
        page.get_by_text('Add to playlist', exact=True).click()
        page.click('#sheet [data-list]')
        page.click('nav a[href="#library"]')
        page.fill('#filter-library', 'name')
        expect(page.locator('.links b')).to_have_text('New name')
        page.click('#layout')
        expect(page.locator('.links.tiles')).to_have_count(0)
        page.click('.links a')
        page.reload()
        expect(page.locator('.row b')).to_have_text('First')
        page.click('.row [data-more]')
        page.get_by_text('Remove from playlist', exact=True).click()
        expect(page.locator('.row')).to_have_count(0)
        page.once("dialog", lambda dialog: dialog.accept())
        page.click('#remove')
        expect(page).to_have_url('https://beta.test/#library')
        expect(page.locator('.links a[href^="#list/"]')).to_have_count(0)

    def test_edit_import_keeps_missing_positions(self):
        page = self.page
        page.evaluate("p=>localStorage.setItem('pulse.playlists', JSON.stringify([p]))", PLAYLIST)
        page.reload()
        page.click('.links a[href="#list/saved"]')
        page.locator('.row [data-more]').last.click()
        page.get_by_text('Move up', exact=True).click()
        expect(page.locator('.row b')).to_have_text(['Last', 'First'])
        self.assertEqual(page.evaluate("JSON.parse(localStorage.getItem('pulse.playlists'))[0].tracks"),
                         [LAST, GAP, FIRST, GAP])
        page.click('#show-missing')
        expect(page.locator('[data-missing="1"]')).to_be_visible()
        expect(page.locator('[data-missing="3"]')).to_be_visible()

    def test_queue_next_append_reorder_restore_and_clear(self):
        page = self.page
        page.goto('https://beta.test/#home')
        for pos, action in [(0, 'Add to queue'), (2, 'Add to queue'), (1, 'Play next')]:
            page.locator('.song-card [data-more]').nth(pos).click()
            page.get_by_text(action, exact=True).click()
        page.click('.queue-link')
        expect(page.locator('.row b')).to_have_text(['First','Last','First'])
        page.click('[data-up="2"]')
        expect(page.locator('.row b')).to_have_text(['First','First','Last'])
        page.reload()
        expect(page.locator('.row b')).to_have_text(['First','First','Last'])
        page.click('[data-drop="1"]')
        expect(page.locator('.row b')).to_have_text(['First','Last'])
        page.click('#clear-queue')
        expect(page.locator('.row b')).to_have_text(['First'])
        page.click('#expand')
        expect(page.locator('#expanded-player')).to_be_visible()
        page.click('#repeat')
        expect(page.locator('#repeat')).to_have_attribute('aria-label','Repeat all')
        page.click('#repeat')
        expect(page.locator('#repeat')).to_have_attribute('aria-label','Repeat one')
        page.click('#expanded-player a[href="#queue"]')
        expect(page.locator('#expanded-player')).not_to_be_visible()

    def test_search_filters_local_files_and_history(self):
        page = self.page
        page.route("**/v1/catalog/search?*", lambda route: route.fulfill(json={
            'tracks':[FIRST], 'artists':[{'id':'a','name':'Artist'}],
            'collections':[{'id':'b','title':'Album','is_album':True}]}))
        page.set_input_files('#local-files', {"name":"Band - Edited file.mp3","mimeType":"audio/mpeg","buffer":b'fixture'})
        expect(page.locator('.row b')).to_have_text('Edited file')
        page.reload()
        expect(page.locator('.row b')).to_have_text('Edited file')
        page.fill('#query', 'edited')
        page.press('#query', 'Enter')
        expect(page.locator('#content h2')).to_have_text(['Songs','On this device','Albums & playlists','Artists'])
        expect(page.locator('.row b')).to_have_text(['First','Edited file'])
        page.click('[data-result="On device"]')
        expect(page.locator('.row b')).to_have_text(['Edited file'])
        page.click('.row [data-like]')
        page.click('nav a[href="#search"]')
        expect(page.locator('.search-history b')).to_have_text('edited')
        page.click('[data-forget="0"]')
        expect(page.locator('.search-history')).to_have_count(0)
        page.goto('https://beta.test/#device')
        page.click('.row [data-more]')
        page.once("dialog", lambda dialog: dialog.accept())
        page.get_by_text('Remove from this browser', exact=True).click()
        expect(page.locator('.row')).to_have_count(0)
        page.goto('https://beta.test/#likes')
        expect(page.locator('.row')).to_have_count(0)

    def test_artist_and_album_saved_in_library(self):
        page = self.page
        page.route("**/v1/catalog/search?*", lambda route: route.fulfill(json={
            'tracks':[dict(FIRST, artist_id='artist', album_id='album')]}))
        page.route("**/v1/catalog/artists/artist", lambda route: route.fulfill(json={
            'tracks':[FIRST], 'artist':{'id':'artist','name':'Test artist'},
            'collections':[{'id':'album','title':'Test album','is_album':True}]}))
        page.route("**/v1/catalog/collections/album", lambda route: route.fulfill(json={
            'tracks':[LAST], 'collection':{'id':'album','title':'Test album','is_album':True}}))
        page.goto('https://beta.test/#search/edited')
        page.click('.row [data-more]')
        page.get_by_text('Go to artist', exact=True).click()
        page.click('#bookmark')
        expect(page.locator('#bookmark')).to_have_text('Following')
        page.click('.card.collections')
        page.click('#bookmark')
        page.goto('https://beta.test/#library')
        page.reload()
        page.click('[data-library="Artists"]')
        expect(page.locator('.links b')).to_have_text('Test artist')
        page.click('[data-library="Albums"]')
        expect(page.locator('.links b')).to_have_text('Test album')
        page.click('.links a')
        expect(page.locator('#bookmark')).to_have_text('Saved')
        page.click('#bookmark')
        expect(page.locator('#bookmark')).to_have_text('Save to library')

    def test_lyrics_file_saved_per_song(self):
        page = self.page
        page.goto('https://beta.test/#home')
        page.click('#lyrics')
        page.set_input_files('#lyric-file', {"name":"sample.lrc","mimeType":"text/plain",
                                             "buffer":b'[00:02.0]second\n[00:00]first'})
        expect(page.locator('#lines button')).to_have_text(['first','second'])
        expect(page.locator('#lines .active')).to_have_text('first')
        page.click('#lyrics-dialog .close')
        page.click('#next')
        page.click('#lyrics')
        expect(page.locator('#lines')).to_contain_text('Choose your own')
        page.click('#lyrics-dialog .close')
        page.click('#prev')
        page.click('#lyrics')
        expect(page.locator('#lines button')).to_have_count(2)

    def test_private_library_sign_in_and_uploaded_song_selection(self):
        page = self.page
        ready = [False]
        page.route("**/v1/library/tracks", lambda route: route.fulfill(
            status=200 if ready[0] else 401,
            json={"tracks": []}))
        def sign_in(route):
            ready[0] = True
            route.fulfill(json={"ready": True})
        page.route("**/v1/library/session", sign_in)
        page.route("**/v1/library/uploads", lambda route: route.fulfill(json={"id": "a" * 32, "size": 8}))
        page.route("**/v1/library/uploads/*", lambda route: route.fulfill(json={"id": "a" * 32, "size": 8}))
        page.goto("https://beta.test/#library")
        page.click('a[href="#server"]')
        expect(page.locator('#server-signin')).to_be_visible()
        page.fill('#server-signin input', 'a' * 40)
        page.click('#server-signin button')
        expect(page.locator('#server-files')).to_have_count(1)
        page.set_input_files('#server-files', {"name": "My recording.wav", "mimeType": "audio/wav", "buffer": b"RIFFDATA"})
        expect(page.locator('#now b')).to_have_text('My recording')
        expect(page.locator('.row b')).to_have_text('My recording')
        expect(page.locator('#message')).to_contain_text('Saved')

    def test_add_songs_without_leaving_playlist(self):
        page = self.page
        page.set_viewport_size({"width": 320, "height": 740})
        page.evaluate("p=>localStorage.setItem('pulse.playlists',JSON.stringify([p]))",
                      dict(PLAYLIST, tracks=[LAST,GAP]))
        page.reload()
        page.click('.links a[href="#list/saved"]')
        page.click('#add-songs')
        page.fill('#add-query', 'edited')
        page.click('#suggestions button')
        expect(page.locator('#suggestions button')).to_be_disabled()
        expect(page.locator('#add-query')).to_have_value('edited')
        page.click('#sheet .close')
        expect(page).to_have_url('https://beta.test/#list/saved')
        expect(page.locator('.row b')).to_have_text(['Last', 'First'])
        page.reload()
        expect(page.locator('#show-missing')).to_have_text('1 needs a match')
        self.assertEqual(page.evaluate("JSON.parse(localStorage.getItem('pulse.playlists'))[0].tracks"),
                         [LAST, GAP, FIRST])

    def test_device_file_uses_blob_after_reload_without_network(self):
        page = self.page
        requests = []
        page.on('request', lambda request: requests.append(request.url))
        page.set_input_files('#local-files', {"name":"Demo - Private file.mp3","mimeType":"audio/mpeg","buffer":b'fixture'})
        expect(page.locator('.row small')).to_have_text('Demo')
        page.reload()
        page.click('.row [data-play]')
        page.wait_for_function("window.testSource?.startsWith('blob:')")
        expect(page.locator('#now b')).to_have_text('Private file')
        page.reload()
        expect(page.locator('#now b')).to_have_text('Private file')
        page.click('#toggle')
        page.wait_for_function("window.testSource?.startsWith('blob:')")
        self.assertFalse(any('/v1/' in url for url in requests))

    def test_storage_full_keeps_form_and_playlist_unchanged(self):
        page = self.page
        page.click('#content [data-create]')
        page.fill('#playlist-form input', 'Keep this name')
        page.evaluate("() => { Storage.prototype.setItem = () => {throw Error('full')} }")
        page.click('#playlist-form button')
        expect(page.locator('#sheet #message')).to_contain_text('Couldn’t save')
        expect(page.locator('#playlist-form input')).to_have_value('Keep this name')
        page.click('#sheet .close')
        expect(page.locator('.links a[href^="#list/"]')).to_have_count(0)
        page.click('#content [data-create]')
        page.fill('#playlist-form input', 'Try again')
        page.click('#playlist-form button')
        expect(page.locator('#sheet #message')).to_contain_text('Couldn’t save')

    def test_player_does_not_wait_for_queue_storage_and_shows_pending_state(self):
        page = self.page
        page.goto('https://beta.test/#home')
        page.evaluate("""() => {
          window.events = []
          const save = Storage.prototype.setItem
          Storage.prototype.setItem = function(key, value) {
            if(key==='pulse.queue') window.events.push('save')
            return save.call(this,key,value)
          }
          document.querySelector('audio').play = () => {
            window.events.push('start')
            return new Promise(resolve=>window.finishStart=resolve)
          }
        }""")
        page.click('.hero [data-play]')
        self.assertEqual(page.evaluate('window.events'), ['start', 'save'])
        expect(page.locator('#toggle')).to_have_attribute('aria-busy', 'true')
        page.evaluate('window.finishStart()')
        expect(page.locator('#toggle')).not_to_have_attribute('aria-busy', 'true')
        self.assertEqual(page.evaluate("performance.getEntriesByName('beta-play-start').length"), 1)
