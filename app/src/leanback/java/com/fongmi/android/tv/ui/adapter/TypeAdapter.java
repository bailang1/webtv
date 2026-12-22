package com.fongmi.android.tv.ui.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Class;
import com.fongmi.android.tv.databinding.AdapterTypeBinding;
import com.fongmi.android.tv.utils.ImgUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TypeAdapter extends RecyclerView.Adapter<TypeAdapter.ViewHolder> {

    private final OnClickListener mListener;
    private final List<Class> mItems;
    private final Map<String, List<String>> mCovers = new HashMap<>();

    public TypeAdapter(OnClickListener listener) {
        mListener = listener;
        mItems = new ArrayList<>();
    }

    public void addAll(List<Class> items) {
        mItems.clear();
        mItems.addAll(items);
        mCovers.clear();
        notifyDataSetChanged();
    }

    public void putCovers(String typeId, List<String> covers) {
        mCovers.put(typeId, covers);
        notifyDataSetChanged();
    }

    public Class get(int position) {
        return mItems.get(position);
    }

    public int indexOf(Class item) {
        return mItems.indexOf(item);
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterTypeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Class item = mItems.get(position);
        holder.binding.name.setText(item.getTypeName());
        holder.binding.getRoot().setSelected(item.isSelected());
        holder.binding.getRoot().setNextFocusUpId(R.id.title);
        holder.binding.getRoot().setNextFocusDownId(R.id.recycler);
        holder.binding.getRoot().setOnClickListener(v -> mListener.onItemClick(item));
        ImageView[] views = { holder.binding.cover0, holder.binding.cover1, holder.binding.cover2,
                holder.binding.reflect0, holder.binding.reflect1, holder.binding.reflect2 };
        List<String> covers = mCovers.get(item.getTypeId());
        for (int i = 0; i < views.length; i++) {
            String url = covers != null && i % 3 < covers.size() ? covers.get(i % 3) : null;
            if (url != null && !url.isEmpty()) {
                ImgUtil.load(item.getTypeName(), url, views[i]);
            } else {
                Glide.with(views[i]).clear(views[i]);
                views[i].setImageDrawable(null);
            }
        }
    }

    public interface OnClickListener {

        void onItemClick(Class item);

        void onRefresh(Class item);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterTypeBinding binding;

        ViewHolder(@NonNull AdapterTypeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
