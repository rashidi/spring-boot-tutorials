'use strict'

module.exports = (navigation, { data } = {}) => {
  if (!Array.isArray(navigation)) return []

  const contentCatalog = data && data.root && data.root.contentCatalog
  const datesByUrl = new Map()

  if (contentCatalog && typeof contentCatalog.getPages === 'function') {
    for (const page of contentCatalog.getPages()) {
      if (!page.out || !page.pub || !page.pub.url) continue
      const attrs = (page.asciidoc && page.asciidoc.attributes) || {}
      datesByUrl.set(page.pub.url, {
        published: typeof attrs['page-published'] === 'string' ? attrs['page-published'].trim() : '',
        updated: typeof attrs['page-updated'] === 'string' ? attrs['page-updated'].trim() : '',
      })
    }
  }

  const tutorials = []
  let navIndex = 0

  for (const root of navigation) {
    if (!Array.isArray(root.items)) continue
    for (const group of root.items) {
      if (!Array.isArray(group.items)) continue
      for (const item of group.items) {
        const dates = datesByUrl.get(item.url) || { published: '', updated: '' }
        const published = dates.published
        const updated = dates.updated
        const latest = updated || published
        tutorials.push({
          content: item.content,
          url: item.url,
          category: group.content,
          published,
          updated,
          latest,
          navIndex: navIndex++,
        })
      }
    }
  }

  tutorials.sort((a, b) => {
    if (a.latest !== b.latest) return b.latest.localeCompare(a.latest)
    if (a.published !== b.published) return b.published.localeCompare(a.published)
    return a.navIndex - b.navIndex
  })

  return tutorials
}
