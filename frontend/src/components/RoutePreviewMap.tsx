import React, { useEffect, useRef } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import type { EstimatedStopLeg, StopType } from '../types/api';

interface RoutePreviewMapProps {
  legs: EstimatedStopLeg[];
  routeGeometry?: [number, number][];
  height?: string;
}

function markerColor(stopType: StopType): { bg: string; border: string; text: string } {
  if (stopType === 'START' || stopType === 'END') {
    return { bg: '#F59E0B', border: '#B45309', text: '#0F172A' };
  }
  if (stopType === 'SCHOOL_DROPOFF' || stopType === 'SCHOOL_PICKUP') {
    return { bg: '#4F46E5', border: '#312E81', text: '#FFFFFF' };
  }
  return { bg: '#10B981', border: '#047857', text: '#FFFFFF' };
}

export function RoutePreviewMap({
  legs,
  routeGeometry,
  height = '380px',
}: RoutePreviewMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);

  // Initialize Leaflet map once
  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current, {
      center: [6.9271, 79.8612], // Colombo default center
      zoom: 12,
      scrollWheelZoom: true,
    });

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(map);

    const group = L.layerGroup().addTo(map);
    mapRef.current = map;
    layerGroupRef.current = group;

    return () => {
      map.remove();
      mapRef.current = null;
      layerGroupRef.current = null;
    };
  }, []);

  // Update markers & road polyline whenever legs or routeGeometry change
  useEffect(() => {
    const map = mapRef.current;
    const group = layerGroupRef.current;
    if (!map || !group) return;

    group.clearLayers();

    const boundsPoints: L.LatLngExpression[] = [];

    // 1. Draw actual road-following polyline (or dashed fallback between stops)
    if (routeGeometry && routeGeometry.length >= 2) {
      const roadLine = L.polyline(routeGeometry, {
        color: '#2563EB',
        weight: 5,
        opacity: 0.88,
        lineJoin: 'round',
      });
      roadLine.addTo(group);
      routeGeometry.forEach((pt) => boundsPoints.push(pt));
    } else {
      const fallbackPts: L.LatLngExpression[] = legs
        .filter((l) => l.latitude != null && l.longitude != null)
        .map((l) => [l.latitude as number, l.longitude as number]);
      if (fallbackPts.length >= 2) {
        L.polyline(fallbackPts, {
          color: '#64748B',
          weight: 3,
          dashArray: '6, 8',
          opacity: 0.8,
        }).addTo(group);
      }
    }

    // 2. Plot numbered markers for every resolved stop
    legs.forEach((leg, idx) => {
      if (leg.latitude == null || leg.longitude == null) return;
      const latLng: L.LatLngExpression = [leg.latitude, leg.longitude];
      boundsPoints.push(latLng);

      const colors = markerColor(leg.stopType);
      const icon = L.divIcon({
        className: 'schoolrun-map-marker',
        html: `<div style="
          width: 30px;
          height: 30px;
          border-radius: 9999px;
          background: ${colors.bg};
          border: 2.5px solid ${colors.border};
          color: ${colors.text};
          font-weight: 800;
          font-size: 12px;
          display: flex;
          align-items: center;
          justify-content: center;
          box-shadow: 0 2px 6px rgba(15, 23, 42, 0.35);
          font-family: Inter, system-ui, sans-serif;
        ">${idx + 1}</div>`,
        iconSize: [30, 30],
        iconAnchor: [15, 15],
        popupAnchor: [0, -16],
      });

      const etaText = leg.estimatedArrivalTime
        ? `ETA ${leg.estimatedArrivalTime.slice(11, 16)}`
        : '';
      const legInfo =
        idx > 0 && leg.distanceFromPreviousKm != null
          ? `<div style="font-size:12px;color:#475569;margin-top:2px;">+${leg.distanceFromPreviousKm} km · ${leg.durationFromPreviousMinutes} min ${etaText ? `· <strong>${etaText}</strong>` : ''}</div>`
          : etaText
          ? `<div style="font-size:12px;color:#475569;margin-top:2px;">Start · <strong>${etaText}</strong></div>`
          : '';

      const popupHtml = `
        <div style="font-family:Inter,system-ui,sans-serif;min-width:170px;">
          <div style="font-size:10px;font-weight:700;text-transform:uppercase;letter-spacing:0.05em;color:#64748B;">
            Stop #${idx + 1} · ${leg.stopType.replace('_', ' ')}
          </div>
          <div style="font-size:13px;font-weight:700;color:#0F172A;margin-top:2px;">
            ${leg.label || leg.stopType}
          </div>
          ${legInfo}
        </div>
      `;

      L.marker(latLng, { icon }).bindPopup(popupHtml).addTo(group);
    });

    if (boundsPoints.length >= 2) {
      map.fitBounds(L.latLngBounds(boundsPoints), { padding: [36, 36] });
    } else if (boundsPoints.length === 1) {
      map.setView(boundsPoints[0], 14);
    }

    // Ensure tiles render properly if container resized
    setTimeout(() => map.invalidateSize(), 100);
  }, [legs, routeGeometry]);

  const hasAnyPoint = legs.some((l) => l.latitude != null && l.longitude != null);

  return (
    <div className="relative rounded-2xl overflow-hidden border border-slate-200 bg-slate-100">
      <div ref={containerRef} style={{ height, width: '100%', zIndex: 1 }} />
      {!hasAnyPoint && (
        <div className="absolute inset-0 z-10 flex items-center justify-center bg-slate-900/40 backdrop-blur-[1px] p-4 text-center">
          <div className="rounded-xl bg-white/95 px-4 py-3 text-xs font-medium text-slate-700 shadow-md max-w-xs">
            Click <strong>Preview Route on Map</strong> (or add Home GPS) to plot stops along the shortest road route.
          </div>
        </div>
      )}
    </div>
  );
}
