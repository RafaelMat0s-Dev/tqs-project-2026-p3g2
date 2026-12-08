import { expect, test } from "@playwright/test";

interface Feed {
  name: string;
  url: string;
}

test.describe("feed GBFS público", () => {
  test("os feeds anunciados respondem através do nginx, no mesmo endereço e sem sessão", async ({
    request,
    baseURL,
  }) => {
    const discovery = await request.get("/gbfs/v3/gbfs.json");
    expect(discovery.status()).toBe(200);

    const { data } = (await discovery.json()) as { data: { feeds: Feed[] } };
    expect(data.feeds.map((feed) => feed.name)).toEqual([
      "system_information",
      "station_information",
      "station_status",
    ]);

    for (const feed of data.feeds) {
      expect(new URL(feed.url).origin).toBe(new URL(baseURL as string).origin);
      const response = await request.get(feed.url);
      expect(response.status()).toBe(200);
    }
  });
});
