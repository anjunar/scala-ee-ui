import { test, expect } from '@playwright/test';

// The corpus of `sbt markupCheck` on the DOM (ARCHITECTURE 16.2): each of its trees rendered by a client, and by a page
// on a server whose batches the player plays. After every change of the trees both show the same nodes, attributes and
// values, with the comments of the virtual components and, as the player works in production, without them.

for (const anchors of [true, false]) {
  test(`A page on a server shows what a client renders, ${anchors ? 'with' : 'without'} the comments`, async ({ page }) => {
    await page.goto('/');
    await page.waitForFunction(() => window.markupFixtures);
    const { rendered, played } = await page.evaluate(anchors => markupFixtures.run(anchors), anchors);
    expect(rendered).toHaveLength(48);
    expect(rendered.join('\n').includes('<!--ui:')).toBe(anchors);
    expect(played).toEqual(rendered);
  });
}
