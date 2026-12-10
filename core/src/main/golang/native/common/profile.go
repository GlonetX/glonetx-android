package common

import (
	"fmt"

	"github.com/metacubex/mihomo/common/convert"
	mihomoconfig "github.com/metacubex/mihomo/config"
)

// UnmarshalProfile accepts Clash YAML and plain or Base64-encoded proxy URI
// lists. URI subscriptions are converted into a minimal selectable Clash
// configuration because they do not contain routing rules or proxy groups.
func UnmarshalProfile(data []byte) (*mihomoconfig.RawConfig, error) {
	rawConfig, err := mihomoconfig.UnmarshalRawConfig(data)
	if err == nil {
		return rawConfig, nil
	}

	subscription, ok := DecodeProxySubscription(data)
	if !ok {
		return nil, err
	}

	proxies, convertErr := convert.ConvertsV2Ray(subscription)
	if convertErr != nil {
		return nil, fmt.Errorf("invalid proxy URI subscription: %w", convertErr)
	}

	rawConfig = mihomoconfig.DefaultRawConfig()
	rawConfig.Proxy = proxies
	rawConfig.ProxyGroup = []map[string]any{{
		"name":    "GLOBAL",
		"type":    "select",
		"proxies": proxyNames(proxies),
	}}
	rawConfig.Rule = []string{"MATCH,GLOBAL"}

	return rawConfig, nil
}

func proxyNames(proxies []map[string]any) []string {
	names := make([]string, 0, len(proxies)+1)
	for _, proxy := range proxies {
		if name, ok := proxy["name"].(string); ok && name != "" {
			names = append(names, name)
		}
	}

	return append(names, "DIRECT")
}
